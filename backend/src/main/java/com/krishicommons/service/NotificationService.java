package com.krishicommons.service;

import com.krishicommons.common.ApiException;
import com.krishicommons.domain.Notification;
import com.krishicommons.domain.Profile;
import com.krishicommons.dto.Dtos;
import com.krishicommons.repo.NotificationRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

/**
 * In-app notifications.
 *
 * The commons notifies sparingly and only about things the reader actually asked for:
 * an answer to their question, their work becoming a knowledge card, a decision on
 * something they reported. There is no engagement loop here by design.
 */
@Service
public class NotificationService {

    private final NotificationRepository notifications;
    private final AuthService auth;

    public NotificationService(NotificationRepository notifications, AuthService auth) {
        this.notifications = notifications;
        this.auth = auth;
    }

    /** Fire-and-forget. Never notifies someone about their own action. */
    public void notify(String profileId, String kind, String title, String body, String link,
                       Profile actor) {
        if (profileId == null) return;
        if (actor != null && actor.id.equals(profileId)) return;
        notifications.save(new Notification(profileId, kind, title, body, link,
                actor == null ? null : actor.handle));
    }

    @Transactional(readOnly = true)
    public List<Dtos.NotificationView> list(int limit) {
        Profile profile = auth.requireProfile();
        return notifications
                .findByProfileIdOrderByCreatedAtDesc(profile.id,
                        PageRequest.of(0, limit <= 0 ? 30 : Math.min(limit, 100)))
                .stream().map(Mapper::notification).toList();
    }

    @Transactional(readOnly = true)
    public Dtos.UnreadCount unreadCount() {
        String profileId = auth.currentProfileId();
        if (profileId == null) return new Dtos.UnreadCount(0);
        return new Dtos.UnreadCount(notifications.countByProfileIdAndReadFalse(profileId));
    }

    @Transactional
    public Dtos.NotificationView markRead(String id) {
        Profile profile = auth.requireProfile();
        Notification notification = notifications.findById(id)
                .orElseThrow(() -> ApiException.notFound("That notification"));
        if (!notification.profileId.equals(profile.id)) {
            throw ApiException.forbidden("That notification is not yours.");
        }
        notification.read = true;
        notifications.save(notification);
        return Mapper.notification(notification);
    }

    @Transactional
    public Dtos.UnreadCount markAllRead() {
        Profile profile = auth.requireProfile();
        List<Notification> unread = notifications.findByProfileIdAndReadFalse(profile.id);
        unread.forEach(n -> n.read = true);
        notifications.saveAll(unread);
        return new Dtos.UnreadCount(0);
    }

    /** Used by the seeder to backdate demo notifications so the list looks lived-in. */
    public void backdate(Notification notification, Instant when) {
        notification.createdAt = when;
        notifications.save(notification);
    }

    public Notification raw(String profileId, String kind, String title, String body, String link,
                            String actorHandle) {
        return notifications.save(
                new Notification(profileId, kind, title, body, link, actorHandle));
    }
}
