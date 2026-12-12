package com.promptforge.repository;

import com.promptforge.entity.Prompt;
import com.promptforge.entity.PromptVersion;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface PromptVersionRepository extends JpaRepository<PromptVersion, UUID> {
    List<PromptVersion> findByPromptOrderByVersionNoDesc(Prompt prompt);
    Optional<PromptVersion> findByPromptAndVersionNo(Prompt prompt, Integer versionNo);
    int countByPrompt(Prompt prompt);
}
