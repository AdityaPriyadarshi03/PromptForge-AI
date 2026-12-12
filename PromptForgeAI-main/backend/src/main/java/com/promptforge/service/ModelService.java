package com.promptforge.service;

import com.promptforge.dto.PlaygroundDtos.ModelCatalogResponse;
import com.promptforge.dto.PlaygroundDtos.ModelResponse;
import com.promptforge.entity.Model;
import com.promptforge.exception.ApiException;
import com.promptforge.observability.UsageService;
import com.promptforge.repository.ModelRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
public class ModelService {

    private final ModelRepository repository;
    private final com.promptforge.ai.OpenAiClient openAiClient;

    public ModelService(ModelRepository repository, com.promptforge.ai.OpenAiClient openAiClient) {
        this.repository = repository;
        this.openAiClient = openAiClient;
    }

    @Transactional(readOnly = true)
    public List<ModelResponse> listEnabled() {
        return repository.findByEnabledTrueOrderByDisplayName().stream()
                .map(ModelResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public ModelCatalogResponse catalog() {
        return new ModelCatalogResponse(listEnabled(), openAiClient.defaultModel(), openAiClient.isConfigured());
    }

    @Transactional(readOnly = true)
    public Model requireModel(String modelName) {
        return repository.findByModelName(modelName)
                .filter(Model::isEnabled)
                .orElseThrow(() -> ApiException.badRequest("Unsupported or disabled model: " + modelName));
    }

    public Double estimateCost(String modelName, Integer promptTokens, Integer completionTokens) {
        try {
            return UsageService.estimateCost(repository.findByModelName(modelName).orElse(null),
                    promptTokens, completionTokens);
        } catch (Exception e) {
            return null;
        }
    }

    @Transactional(readOnly = true)
    public List<ModelResponse> listAll() {
        return repository.findAll().stream().map(ModelResponse::from).toList();
    }

    @Transactional
    public ModelResponse update(UUID id, Boolean enabled) {
        Model m = repository.findById(id).orElseThrow(() -> ApiException.notFound("Model not found"));
        if (enabled != null) m.setEnabled(enabled);
        return ModelResponse.from(repository.save(m));
    }
}
