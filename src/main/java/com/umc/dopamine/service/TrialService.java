package com.umc.dopamine.service;

import com.umc.dopamine.dto.TrialCreateRequest;
import com.umc.dopamine.dto.TrialCreateRequest.OptionRequest;
import com.umc.dopamine.dto.TrialCreateResponse;
import com.umc.dopamine.entity.Category;
import com.umc.dopamine.entity.Trial;
import com.umc.dopamine.entity.TrialOption;
import com.umc.dopamine.global.exception.BusinessException;
import com.umc.dopamine.global.exception.ErrorCode;
import com.umc.dopamine.repository.CategoryRepository;
import com.umc.dopamine.repository.TrialOptionRepository;
import com.umc.dopamine.repository.TrialRepository;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class TrialService {

    private static final int TITLE_MIN_LENGTH = 2;
    private static final int TITLE_MAX_LENGTH = 40;
    private static final int CONTENT_MIN_LENGTH = 1;
    private static final int CONTENT_MAX_LENGTH = 2000;
    private static final int LABEL_MAX_LENGTH = 80;

    private final CategoryRepository categoryRepository;
    private final TrialRepository trialRepository;
    private final TrialOptionRepository trialOptionRepository;

    /** 재판과 선택지를 한 트랜잭션으로 저장한다. */
    @Transactional
    public TrialCreateResponse createTrial(Long authorId, TrialCreateRequest request) {
        String title = trimToNull(request.title());
        String content = trimToNull(request.body());
        validateTitleAndContent(request.categoryId(), title, content);
        List<String> labels = validateOptions(request.options());

        Category category = categoryRepository.findById(request.categoryId())
                .orElseThrow(() -> new BusinessException(ErrorCode.CATEGORY_NOT_FOUND));

        Trial trial = trialRepository.save(new Trial(authorId, category, title, content));
        List<TrialOption> options = new ArrayList<>();
        for (int i = 0; i < labels.size(); i++) {
            options.add(new TrialOption(trial, labels.get(i), i + 1));
        }
        trialOptionRepository.saveAll(options);
        return new TrialCreateResponse(trial.getId());
    }

    private void validateTitleAndContent(Long categoryId, String title, String content) {
        boolean valid = categoryId != null
                && title != null && title.length() >= TITLE_MIN_LENGTH && title.length() <= TITLE_MAX_LENGTH
                && content != null && content.length() >= CONTENT_MIN_LENGTH && content.length() <= CONTENT_MAX_LENGTH;
        if (!valid) {
            throw new BusinessException(ErrorCode.INVALID_INPUT,
                    "제목은 %d~%d자, 본문은 %d~%d자로 입력해 주세요."
                            .formatted(TITLE_MIN_LENGTH, TITLE_MAX_LENGTH, CONTENT_MIN_LENGTH, CONTENT_MAX_LENGTH));
        }
    }

    /**
     * 선택지의 개수와 이름을 검증하고 입력 순서대로 반환한다.
     *
     * @author 최준혁
     */
    private List<String> validateOptions(List<OptionRequest> options) {
        if (options == null || options.size() != TrialOption.REQUIRED_COUNT) {
            throw new BusinessException(ErrorCode.TRIAL_OPTIONS_INVALID);
        }
        List<String> labels = new ArrayList<>();
        Set<String> uniqueLabels = new HashSet<>();
        for (OptionRequest option : options) {
            String label = option == null ? null : trimToNull(option.label());
            if (label == null || label.length() > LABEL_MAX_LENGTH || !uniqueLabels.add(label)) {
                throw new BusinessException(ErrorCode.TRIAL_OPTIONS_INVALID);
            }
            labels.add(label);
        }
        return labels;
    }

    private String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.strip();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
