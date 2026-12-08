package br.ufu.facom.controlplane.service;

import br.ufu.facom.controlplane.domain.RiskLabel;
import br.ufu.facom.controlplane.dto.BenchmarkReportResponse;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class BenchmarkMetricsCalculatorTest {

    @Test
    void shouldComputeAccuracyMacroF1AndPerClassMetrics() {
        List<BenchmarkMetricsCalculator.LabelPair> pairs = List.of(
                new BenchmarkMetricsCalculator.LabelPair(RiskLabel.INDICATOR, RiskLabel.INDICATOR),
                new BenchmarkMetricsCalculator.LabelPair(RiskLabel.INDICATOR, RiskLabel.IDEATION),
                new BenchmarkMetricsCalculator.LabelPair(RiskLabel.IDEATION, RiskLabel.IDEATION),
                new BenchmarkMetricsCalculator.LabelPair(RiskLabel.ATTEMPT, RiskLabel.ATTEMPT)
        );

        BenchmarkMetricsCalculator.ClassificationSummary summary =
                BenchmarkMetricsCalculator.computeClassificationMetrics(pairs);

        assertThat(summary.evaluatedCount()).isEqualTo(4);
        assertThat(summary.accuracy()).isEqualTo(0.75);
        assertThat(summary.macroF1()).isEqualTo(0.7778);
        assertThat(summary.perClassMetrics()).hasSize(4);

        BenchmarkReportResponse.ClassMetric indicator = summary.perClassMetrics().stream()
                .filter(m -> m.label() == RiskLabel.INDICATOR)
                .findFirst()
                .orElseThrow();
        assertThat(indicator.precision()).isEqualTo(1.0);
        assertThat(indicator.recall()).isEqualTo(0.5);
        assertThat(indicator.f1Score()).isEqualTo(0.6667);
    }

    @Test
    void shouldComputeExactCohensKappaAndConfusionMatrix() {
        List<BenchmarkMetricsCalculator.LabelPair> pairs = List.of(
                new BenchmarkMetricsCalculator.LabelPair(RiskLabel.INDICATOR, RiskLabel.INDICATOR),
                new BenchmarkMetricsCalculator.LabelPair(RiskLabel.INDICATOR, RiskLabel.INDICATOR),
                new BenchmarkMetricsCalculator.LabelPair(RiskLabel.IDEATION, RiskLabel.IDEATION),
                new BenchmarkMetricsCalculator.LabelPair(RiskLabel.INDICATOR, RiskLabel.IDEATION)
        );

        BenchmarkReportResponse.PairwiseAgreementMetric result =
                BenchmarkMetricsCalculator.computePairwiseAgreement("gpt-4o-mini", "gemini-3.5-flash-lite", pairs);

        assertThat(result.sharedComments()).isEqualTo(4);
        assertThat(result.exactMatches()).isEqualTo(3);
        assertThat(result.agreementRate()).isEqualTo(0.75);
        assertThat(result.cohensKappa()).isEqualTo(0.5);
        assertThat(result.confusionMatrix().get(RiskLabel.INDICATOR).get(RiskLabel.IDEATION)).isEqualTo(1);
    }

    @Test
    void shouldReturnNullRatesWhenNoSharedPredictionsExist() {
        BenchmarkReportResponse.PairwiseAgreementMetric result =
                BenchmarkMetricsCalculator.computePairwiseAgreement("gpt-4o-mini", "tfidf-xgboost", List.of());

        assertThat(result.sharedComments()).isZero();
        assertThat(result.agreementRate()).isNull();
        assertThat(result.cohensKappa()).isNull();
    }

    @Test
    void shouldComputeLatencyMeanP50AndP95() {
        BenchmarkMetricsCalculator.LatencySummary summary =
                BenchmarkMetricsCalculator.computeLatencySummary(List.of(100, 10, 50, 40, 20, 90, 30, 80, 70, 60));

        assertThat(summary.meanMs()).isEqualTo(55.0);
        assertThat(summary.p50Ms()).isEqualTo(50);
        assertThat(summary.p95Ms()).isEqualTo(100);
    }
}