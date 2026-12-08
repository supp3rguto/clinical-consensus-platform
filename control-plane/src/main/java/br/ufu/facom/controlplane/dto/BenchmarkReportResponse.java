package br.ufu.facom.controlplane.dto;

import br.ufu.facom.controlplane.domain.ModelFamily;
import br.ufu.facom.controlplane.domain.RiskLabel;

import java.util.List;
import java.util.Map;

public record BenchmarkReportResponse(
        List<String> selectedModels,
        String externalVideoId,
        String pipelineVersion,
        int totalCommentsInScope,
        int totalArbitratedComments,
        SubsetConsensusSummary subsetConsensus,
        List<PairwiseAgreementMetric> pairwiseAgreements,
        List<ModelBenchmarkMetric> modelBenchmarks
) {
    public record SubsetConsensusSummary(
            int comparableComments,
            int unanimousCount,
            int divergentCount,
            int incompleteCount,
            Double consensusRate
    ) {
    }

    public record PairwiseAgreementMetric(
            String modelA,
            String modelB,
            int sharedComments,
            int exactMatches,
            Double agreementRate,
            Double cohensKappa,
            Map<RiskLabel, Map<RiskLabel, Integer>> confusionMatrix
    ) {
    }

    public record ClassMetric(
            RiskLabel label,
            int support,
            int predictedCount,
            int truePositives,
            double precision,
            double recall,
            double f1Score
    ) {
    }

    public record ModelBenchmarkMetric(
            String modelKey,
            String displayName,
            ModelFamily family,
            int totalPredictions,
            int successCount,
            int timeoutCount,
            int errorCount,
            int evaluatedAgainstGroundTruth,
            Double accuracy,
            Double macroF1,
            List<ClassMetric> perClassMetrics,
            Double meanLatencyMs,
            Integer p50LatencyMs,
            Integer p95LatencyMs
    ) {
    }
}