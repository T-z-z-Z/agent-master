package com.chengming.med.modules.personal;

import java.time.LocalDateTime;

public record FavoriteRow(long id, String targetType, long targetId, LocalDateTime createdAt) {
}
