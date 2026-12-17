package DoAn2026.SocialService.Client;

import lombok.extern.slf4j.Slf4j;

import java.util.List;

/**
 * Push giả cho môi trường dev: chỉ ghi log, che token.
 */
@Slf4j
public class LogPushSender implements PushSender {

    @Override
    public List<String> send(List<PushMessage> messages) {
        for (PushMessage message : messages) {
            log.info("[PUSH] to={} title=\"{}\" body=\"{}\" data={}",
                    mask(message.getToken()), message.getTitle(), message.getBody(), message.getData());
        }
        return List.of();
    }

    private static String mask(String token) {
        if (token == null || token.length() < 12) {
            return "***";
        }
        return token.substring(0, 8) + "***" + token.substring(token.length() - 4);
    }
}
