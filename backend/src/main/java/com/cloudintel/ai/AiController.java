package com.cloudintel.ai;

import com.cloudintel.ai.AiService.AnswerText;
import com.cloudintel.ai.AiService.Summary;
import com.cloudintel.auth.CurrentUser;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/ai")
class AiController {

    private final AiService ai;

    AiController(AiService ai) {
        this.ai = ai;
    }

    record QuestionRequest(
            @NotBlank(message = "Type a question.") @Size(max = 500, message = "Use a shorter question.")
                    String question) {}

    @GetMapping("/summary")
    Summary summary(@AuthenticationPrincipal CurrentUser user) {
        return ai.summary(user.workspaceId());
    }

    @PostMapping("/ask")
    AnswerText ask(@AuthenticationPrincipal CurrentUser user, @Valid @RequestBody QuestionRequest body) {
        return ai.answer(user.workspaceId(), body.question());
    }
}
