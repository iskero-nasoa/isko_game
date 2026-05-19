package com.gamearena.controller;

import com.gamearena.dto.GameMoveDto;
import com.gamearena.dto.GameStateDto;
import com.gamearena.model.User;
import com.gamearena.service.GameService;
import com.gamearena.service.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Controller;

import java.security.Principal;

@Controller
@RequiredArgsConstructor
public class GameWebSocketController {

    private final GameService gameService;
    private final UserService userService;
    private final SimpMessagingTemplate messagingTemplate;

    @MessageMapping("/game/move")
    public void handleMove(@Payload GameMoveDto dto, Principal principal) {
        User user = userService.findByUsername(principal.getName());
        GameStateDto state;
        try {
            state = gameService.makeMove(dto.getSessionId(), user.getId(), dto.getPosition());
        } catch (IllegalStateException | IllegalArgumentException ex) {
            // Send error only back to this user so bad moves don't pollute the session topic
            state = GameStateDto.builder()
                    .sessionId(dto.getSessionId())
                    .message("ERROR: " + ex.getMessage())
                    .build();
        }
        messagingTemplate.convertAndSend("/topic/game/" + dto.getSessionId(), state);
    }
}
