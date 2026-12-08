package br.ufu.facom.controlplane.service;

import br.ufu.facom.controlplane.domain.Comment;
import br.ufu.facom.controlplane.domain.CommentStatus;
import br.ufu.facom.controlplane.domain.ExecutionStatus;
import br.ufu.facom.controlplane.domain.ModelPrediction;
import br.ufu.facom.controlplane.domain.ModelRegistry;
import br.ufu.facom.controlplane.domain.RiskLabel;
import br.ufu.facom.controlplane.dto.AgreementState;
import br.ufu.facom.controlplane.dto.BenchmarkReportResponse;
import br.ufu.facom.controlplane.dto.CommentDetailResponse;
import br.ufu.facom.controlplane.dto.ComparisonQueueResponse;
import br.ufu.facom.controlplane.exception.ResourceNotFoundException;
import br.ufu.facom.controlplane.repository.ModelPredictionRepository;
import br.ufu.facom.controlplane.repository.ModelRegistryRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class ComparisonBenchmarkService {

    private final ModelRegistryRepository modelRegistryRepository;
    private final ModelPredictionRepository predictionRepository;

    public ComparisonBenchmarkService(
            ModelRegistryRepository modelRegistryRepository,
            ModelPredictionRepository predictionRepository
    ) {
        this.modelRegistryRepository = modelRegistryRepository;
        this.predictionRepository = predictionRepository;
    }

    @Transactional(readOnly = true)
    public ComparisonQueueResponse getComparisonQueue(
            List<String> requestedModelKeys,
            boolean divergentOnly,
            CommentStatus statusFilter,
            String externalVideoId,
            String pipelineVersion
    ) {
        List<ModelRegistry> resolvedModels = validateAndResolveModels(requestedModelKeys);
        List<String> selectedModelKeys = resolvedModels.stream().map(ModelRegistry::getModelKey).toList();

        Map<Long, CommentGroup> groups = loadGroupedPredictions(selectedModelKeys, externalVideoId, pipelineVersion);

        int unanimousCount = 0;
        int divergentCount = 0;
        int incompleteCount = 0;
        List<ComparisonQueueResponse.ComparisonQueueItem> items = new ArrayList<>();

        for (CommentGroup group : groups.values()) {
            Comment comment = group.comment();
            if (statusFilter != null && comment.getStatus() != statusFilter) {
                continue;
            }

            AgreementEvaluation eval = evaluateAgreement(selectedModelKeys, group.predictionsByModelKey());
            switch (eval.state()) {
                case UNANIMOUS -> unanimousCount++;
                case DIVERGENT -> divergentCount++;
                case INCOMPLETE -> incompleteCount++;
            }

            if (divergentOnly && eval.state() != AgreementState.DIVERGENT) {
                continue;
            }

            Map<String, CommentDetailResponse.PredictionSummary> summaryMap = new LinkedHashMap<>();
            for (String key : selectedModelKeys) {
                ModelPrediction prediction = group.predictionsByModelKey().get(key);
                if (prediction != null) {
                    summaryMap.put(key, CommentDetailResponse.PredictionSummary.from(prediction));
                }
            }

            items.add(new ComparisonQueueResponse.ComparisonQueueItem(
                    comment.getId(),
                    comment.getExternalCommentId(),
                    comment.getVideo().getExternalVideoId(),
                    comment.getVideo().getTitle(),
                    comment.getTextContent(),
                    comment.getStatus(),
                    comment.getGroundTruthLabel(),
                    eval.state(),
                    eval.distinctLabels(),
                    summaryMap
            ));
        }

        int totalMatched = unanimousCount + divergentCount + incompleteCount;
        return new ComparisonQueueResponse(
                selectedModelKeys,
                totalMatched,
                unanimousCount,
                divergentCount,
                incompleteCount,
                items
        );
    }

    @Transactional(readOnly = true)
    public BenchmarkReportResponse generateBenchmarkReport(
            List<String> requestedModelKeys,
            String externalVideoId,
            String pipelineVersion
    ) {
        List<ModelRegistry> resolvedModels = validateAndResolveModels(requestedModelKeys);
        List<String> selectedModelKeys = resolvedModels.stream().map(ModelRegistry::getModelKey).toList();

        Map<Long, CommentGroup> groups = loadGroupedPredictions(selectedModelKeys, externalVideoId, pipelineVersion);

        int arbitratedCount = 0;
        int unanimousCount = 0;
        int divergentCount = 0;
        int incompleteCount = 0;

        for (CommentGroup group : groups.values()) {
            if (group.comment().getGroundTruthLabel() != null) {
                arbitratedCount++;
            }
            AgreementEvaluation eval = evaluateAgreement(selectedModelKeys, group.predictionsByModelKey());
            switch (eval.state()) {
                case UNANIMOUS -> unanimousCount++;
                case DIVERGENT -> divergentCount++;
                case INCOMPLETE -> incompleteCount++;
            }
        }

        int comparable = unanimousCount + divergentCount;
        Double consensusRate = comparable == 0
                ? null
                : BenchmarkMetricsCalculator.round4((double) unanimousCount / comparable);

        BenchmarkReportResponse.SubsetConsensusSummary subsetConsensus =
                new BenchmarkReportResponse.SubsetConsensusSummary(
                        comparable,
                        unanimousCount,
                        divergentCount,
                        incompleteCount,
                        consensusRate
                );

        List<BenchmarkReportResponse.PairwiseAgreementMetric> pairwiseMetrics = new ArrayList<>();
        for (int i = 0; i < selectedModelKeys.size(); i++) {
            for (int j = i + 1; j < selectedModelKeys.size(); j++) {
                String modelA = selectedModelKeys.get(i);
                String modelB = selectedModelKeys.get(j);
                List<BenchmarkMetricsCalculator.LabelPair> pairs = new ArrayList<>();

                for (CommentGroup group : groups.values()) {
                    ModelPrediction predA = group.predictionsByModelKey().get(modelA);
                    ModelPrediction predB = group.predictionsByModelKey().get(modelB);
                    if (isSuccessful(predA) && isSuccessful(predB)) {
                        pairs.add(new BenchmarkMetricsCalculator.LabelPair(
                                predA.getPredictedLabel(),
                                predB.getPredictedLabel()
                        ));
                    }
                }

                pairwiseMetrics.add(BenchmarkMetricsCalculator.computePairwiseAgreement(modelA, modelB, pairs));
            }
        }

        List<BenchmarkReportResponse.ModelBenchmarkMetric> modelBenchmarks = new ArrayList<>();
        for (ModelRegistry model : resolvedModels) {
            String key = model.getModelKey();
            int totalPredictions = 0;
            int successCount = 0;
            int timeoutCount = 0;
            int errorCount = 0;
            List<Integer> latencies = new ArrayList<>();
            List<BenchmarkMetricsCalculator.LabelPair> truthPairs = new ArrayList<>();

            for (CommentGroup group : groups.values()) {
                ModelPrediction prediction = group.predictionsByModelKey().get(key);
                if (prediction == null) {
                    continue;
                }
                totalPredictions++;
                switch (prediction.getExecutionStatus()) {
                    case SUCCESS -> {
                        successCount++;
                        latencies.add(prediction.getLatencyMs());
                        RiskLabel groundTruth = group.comment().getGroundTruthLabel();
                        if (groundTruth != null && prediction.getPredictedLabel() != null) {
                            truthPairs.add(new BenchmarkMetricsCalculator.LabelPair(
                                    groundTruth,
                                    prediction.getPredictedLabel()
                            ));
                        }
                    }
                    case TIMEOUT -> timeoutCount++;
                    case ERROR -> errorCount++;
                }
            }

            BenchmarkMetricsCalculator.ClassificationSummary cls =
                    BenchmarkMetricsCalculator.computeClassificationMetrics(truthPairs);
            BenchmarkMetricsCalculator.LatencySummary latency =
                    BenchmarkMetricsCalculator.computeLatencySummary(latencies);

            modelBenchmarks.add(new BenchmarkReportResponse.ModelBenchmarkMetric(
                    model.getModelKey(),
                    model.getDisplayName(),
                    model.getFamily(),
                    totalPredictions,
                    successCount,
                    timeoutCount,
                    errorCount,
                    cls.evaluatedCount(),
                    cls.accuracy(),
                    cls.macroF1(),
                    cls.perClassMetrics(),
                    latency.meanMs(),
                    latency.p50Ms(),
                    latency.p95Ms()
            ));
        }

        return new BenchmarkReportResponse(
                selectedModelKeys,
                externalVideoId,
                pipelineVersion,
                groups.size(),
                arbitratedCount,
                subsetConsensus,
                pairwiseMetrics,
                modelBenchmarks
        );
    }

    private List<ModelRegistry> validateAndResolveModels(List<String> requestedModelKeys) {
        if (requestedModelKeys == null || requestedModelKeys.isEmpty()) {
            throw new IllegalArgumentException("At least one modelKey must be provided in 'models'");
        }

        Set<String> normalized = new LinkedHashSet<>();
        for (String key : requestedModelKeys) {
            if (key != null && !key.isBlank()) {
                normalized.add(key.trim());
            }
        }
        if (normalized.isEmpty()) {
            throw new IllegalArgumentException("At least one non-blank modelKey must be provided in 'models'");
        }

        Map<String, ModelRegistry> foundByKey = modelRegistryRepository.findByModelKeyInAndActiveTrue(normalized)
                .stream()
                .collect(Collectors.toMap(ModelRegistry::getModelKey, Function.identity()));

        List<String> missing = normalized.stream()
                .filter(k -> !foundByKey.containsKey(k))
                .toList();
        if (!missing.isEmpty()) {
            throw new ResourceNotFoundException("Active registered models not found: " + String.join(", ", missing));
        }

        return normalized.stream().map(foundByKey::get).toList();
    }

    private Map<Long, CommentGroup> loadGroupedPredictions(
            List<String> selectedModelKeys,
            String externalVideoId,
            String pipelineVersion
    ) {
        List<ModelPrediction> rows = predictionRepository.findDetailedByModelKeys(selectedModelKeys);
        Map<Long, CommentGroup> groups = new LinkedHashMap<>();

        for (ModelPrediction prediction : rows) {
            if (externalVideoId != null && !externalVideoId.isBlank()
                    && !externalVideoId.equals(prediction.getComment().getVideo().getExternalVideoId())) {
                continue;
            }
            if (pipelineVersion != null && !pipelineVersion.isBlank()
                    && !pipelineVersion.equals(prediction.getPipelineVersion())) {
                continue;
            }

            Comment comment = prediction.getComment();
            CommentGroup group = groups.computeIfAbsent(
                    comment.getId(),
                    id -> new CommentGroup(comment, new LinkedHashMap<>())
            );

            group.predictionsByModelKey().putIfAbsent(prediction.getModel().getModelKey(), prediction);
        }

        return groups;
    }

    private AgreementEvaluation evaluateAgreement(
            List<String> selectedModelKeys,
            Map<String, ModelPrediction> predictionsByModelKey
    ) {
        Set<RiskLabel> distinctLabels = EnumSet.noneOf(RiskLabel.class);
        int successfulCount = 0;

        for (String key : selectedModelKeys) {
            ModelPrediction prediction = predictionsByModelKey.get(key);
            if (isSuccessful(prediction)) {
                successfulCount++;
                distinctLabels.add(prediction.getPredictedLabel());
            }
        }

        List<RiskLabel> labelList = new ArrayList<>(distinctLabels);
        if (successfulCount < selectedModelKeys.size()) {
            return new AgreementEvaluation(AgreementState.INCOMPLETE, labelList);
        }
        AgreementState state = distinctLabels.size() <= 1
                ? AgreementState.UNANIMOUS
                : AgreementState.DIVERGENT;
        return new AgreementEvaluation(state, labelList);
    }

    private boolean isSuccessful(ModelPrediction prediction) {
        return prediction != null
                && prediction.getExecutionStatus() == ExecutionStatus.SUCCESS
                && prediction.getPredictedLabel() != null;
    }

    private record CommentGroup(
            Comment comment,
            Map<String, ModelPrediction> predictionsByModelKey
    ) {
    }

    private record AgreementEvaluation(
            AgreementState state,
            List<RiskLabel> distinctLabels
    ) {
    }
}