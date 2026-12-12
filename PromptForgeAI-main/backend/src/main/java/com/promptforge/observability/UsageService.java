package com.promptforge.observability;

import com.promptforge.entity.Model;
import com.promptforge.entity.UsageRecord;
import com.promptforge.entity.User;
import com.promptforge.repository.UsageRecordRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
@Slf4j
public class UsageService {

    private final UsageRecordRepository repository;

    public UsageService(UsageRecordRepository repository) {
        this.repository = repository;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void record(User user, String source, String modelName, Integer promptTokens,
                       Integer completionTokens, Double costUsd, Long latencyMs, boolean success) {
        try {
            int prompt = promptTokens == null ? 0 : promptTokens;
            int completion = completionTokens == null ? 0 : completionTokens;
            repository.save(UsageRecord.builder()
                    .user(user)
                    .source(source)
                    .model(modelName)
                    .promptTokens(promptTokens)
                    .completionTokens(completionTokens)
                    .totalTokens(prompt + completion)
                    .costUsd(costUsd)
                    .latencyMs(latencyMs)
                    .status(success ? "SUCCESS" : "FAILED")
                    .build());
        } catch (Exception e) {
            log.warn("Failed to record usage: {}", e.getMessage());
        }
    }

    public static Double estimateCost(Model model, Integer promptTokens, Integer completionTokens) {
        if (model == null || model.getInputCostPer1m() == null) return null;
        double in = promptTokens == null ? 0 : promptTokens;
        double out = model.getOutputCostPer1m() == null ? 0 : (completionTokens == null ? 0 : completionTokens);
        return (in / 1_000_000.0) * model.getInputCostPer1m()
                + (out / 1_000_000.0) * model.getOutputCostPer1m();
    }
}
