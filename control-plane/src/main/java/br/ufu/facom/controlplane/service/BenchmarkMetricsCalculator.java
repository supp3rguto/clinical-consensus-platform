package br.ufu.facom.controlplane.service;

import br.ufu.facom.controlplane.domain.RiskLabel;
import br.ufu.facom.controlplane.dto.BenchmarkReportResponse;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class BenchmarkMetricsCalculator {

    private BenchmarkMetricsCalculator() {
    }

    public record LabelPair(RiskLabel first, RiskLabel second) {
    }

    public record ClassificationSummary(
            int evaluatedCount,
            Double accuracy,
            Double macroF1,
            List<BenchmarkReportResponse.ClassMetric> perClassMetrics
    ) {
    }

    public record LatencySummary(
            Double meanMs,
            Integer p50Ms,
            Integer p95Ms
    ) {
    }

    public static ClassificationSummary computeClassificationMetrics(List<LabelPair> truthAndPredicted) {
        Map<RiskLabel, Integer> tp = zeroCounts();
        Map<RiskLabel, Integer> fp = zeroCounts();
        Map<RiskLabel, Integer> fn = zeroCounts();
        Map<RiskLabel, Integer> support = zeroCounts();
        Map<RiskLabel, Integer> predictedCount = zeroCounts();

        int correct = 0;
        for (LabelPair pair : truthAndPredicted) {
            RiskLabel truth = pair.first();
            RiskLabel predicted = pair.second();
            support.merge(truth, 1, Integer::sum);
            predictedCount.merge(predicted, 1, Integer::sum);

            if (truth == predicted) {
                correct++;
                tp.merge(truth, 1, Integer::sum);
            } else {
                fn.merge(truth, 1, Integer::sum);
                fp.merge(predicted, 1, Integer::sum);
            }
        }

        List<BenchmarkReportResponse.ClassMetric> classMetrics = new ArrayList<>();
        double f1Sum = 0.0;
        int activeClasses = 0;

        for (RiskLabel label : RiskLabel.values()) {
            int labelTp = tp.get(label);
            int labelFp = fp.get(label);
            int labelFn = fn.get(label);
            int labelSupport = support.get(label);
            int labelPred = predictedCount.get(label);

            double precision = (labelTp + labelFp) == 0 ? 0.0 : (double) labelTp / (labelTp + labelFp);
            double recall = (labelTp + labelFn) == 0 ? 0.0 : (double) labelTp / (labelTp + labelFn);
            double f1 = (precision + recall) == 0.0 ? 0.0 : (2.0 * precision * recall) / (precision + recall);

            if (labelSupport > 0 || labelPred > 0) {
                f1Sum += f1;
                activeClasses++;
            }

            classMetrics.add(new BenchmarkReportResponse.ClassMetric(
                    label,
                    labelSupport,
                    labelPred,
                    labelTp,
                    round4(precision),
                    round4(recall),
                    round4(f1)
            ));
        }

        int total = truthAndPredicted.size();
        Double accuracy = total == 0 ? null : round4((double) correct / total);
        Double macroF1 = activeClasses == 0 ? null : round4(f1Sum / activeClasses);

        return new ClassificationSummary(total, accuracy, macroF1, classMetrics);
    }

    public static BenchmarkReportResponse.PairwiseAgreementMetric computePairwiseAgreement(
            String modelA,
            String modelB,
            List<LabelPair> pairedLabels
    ) {
        Map<RiskLabel, Map<RiskLabel, Integer>> matrix = new LinkedHashMap<>();
        for (RiskLabel row : RiskLabel.values()) {
            Map<RiskLabel, Integer> cols = new LinkedHashMap<>();
            for (RiskLabel col : RiskLabel.values()) {
                cols.put(col, 0);
            }
            matrix.put(row, cols);
        }

        int n = pairedLabels.size();
        if (n == 0) {
            return new BenchmarkReportResponse.PairwiseAgreementMetric(
                    modelA, modelB, 0, 0, null, null, matrix
            );
        }

        Map<RiskLabel, Integer> countA = zeroCounts();
        Map<RiskLabel, Integer> countB = zeroCounts();
        int matches = 0;

        for (LabelPair pair : pairedLabels) {
            RiskLabel labelA = pair.first();
            RiskLabel labelB = pair.second();
            countA.merge(labelA, 1, Integer::sum);
            countB.merge(labelB, 1, Integer::sum);
            matrix.get(labelA).merge(labelB, 1, Integer::sum);
            if (labelA == labelB) {
                matches++;
            }
        }

        double observedAgreement = (double) matches / n;
        double expectedAgreement = 0.0;
        for (RiskLabel label : RiskLabel.values()) {
            double probA = (double) countA.get(label) / n;
            double probB = (double) countB.get(label) / n;
            expectedAgreement += probA * probB;
        }

        double kappa;
        if (Math.abs(1.0 - expectedAgreement) < 1e-12) {
            kappa = Math.abs(observedAgreement - 1.0) < 1e-12 ? 1.0 : 0.0;
        } else {
            kappa = (observedAgreement - expectedAgreement) / (1.0 - expectedAgreement);
        }

        return new BenchmarkReportResponse.PairwiseAgreementMetric(
                modelA,
                modelB,
                n,
                matches,
                round4(observedAgreement),
                round4(kappa),
                matrix
        );
    }

    public static LatencySummary computeLatencySummary(List<Integer> latenciesMs) {
        if (latenciesMs.isEmpty()) {
            return new LatencySummary(null, null, null);
        }

        List<Integer> sorted = new ArrayList<>(latenciesMs);
        Collections.sort(sorted);

        long sum = 0;
        for (int value : sorted) {
            sum += value;
        }
        double mean = (double) sum / sorted.size();

        return new LatencySummary(
                round2(mean),
                nearestRankPercentile(sorted, 0.50),
                nearestRankPercentile(sorted, 0.95)
        );
    }

    private static int nearestRankPercentile(List<Integer> sorted, double percentile) {
        int index = (int) Math.ceil(percentile * sorted.size()) - 1;
        int bounded = Math.max(0, Math.min(index, sorted.size() - 1));
        return sorted.get(bounded);
    }

    private static Map<RiskLabel, Integer> zeroCounts() {
        Map<RiskLabel, Integer> counts = new EnumMap<>(RiskLabel.class);
        for (RiskLabel label : RiskLabel.values()) {
            counts.put(label, 0);
        }
        return counts;
    }

    static double round4(double value) {
        return Math.round(value * 10_000.0) / 10_000.0;
    }

    static double round2(double value) {
        return Math.round(value * 100.0) / 100.0;
    }
}