package com.autojobapply.ai.prompt;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PromptTemplateService {

    private final PromptTemplateRepository repository;

    public PromptTemplateService(PromptTemplateRepository repository) {
        this.repository = repository;
    }

    @Transactional(readOnly = true)
    public PromptTemplate requireActive(String purpose) {
        return repository.findFirstByPurposeAndActiveTrueOrderByVersionDesc(purpose)
                .orElseThrow(() -> com.autojobapply.common.exception.Exceptions.notFound(
                        "Prompt template not found for purpose " + purpose
                ));
    }
}
