package com.shzm.user.api;

import com.shzm.auth.domain.User;
import com.shzm.auth.repository.UserRepository;
import com.shzm.common.exception.ResourceNotFoundException;
import com.shzm.history.repository.RecognitionHistoryRepository;
import com.shzm.security.UserPrincipal;
import com.shzm.user.api.dto.UserProfileResponse;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/users")
public class UserController {

    private final UserRepository userRepository;
    private final RecognitionHistoryRepository historyRepository;

    public UserController(UserRepository userRepository, RecognitionHistoryRepository historyRepository) {
        this.userRepository = userRepository;
        this.historyRepository = historyRepository;
    }

    @GetMapping("/me")
    public ResponseEntity<UserProfileResponse> getCurrentUser(@AuthenticationPrincipal UserPrincipal principal) {
        User user = userRepository.findByPublicId(principal.publicId())
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        long total = historyRepository.countByUserId(principal.id());
        long matched = historyRepository.countMatchedByUserId(principal.id());
        double matchRate = total > 0 ? ((double) matched / total) * 100.0 : 0.0;
        String topArtist = historyRepository.findTopArtistByUserId(principal.id()).orElse(null);

        return ResponseEntity.ok(new UserProfileResponse(
                user.publicId(),
                user.email(),
                user.role(),
                user.createdAt(),
                total,
                matched,
                Math.round(matchRate * 10.0) / 10.0,
                topArtist
        ));
    }
}
