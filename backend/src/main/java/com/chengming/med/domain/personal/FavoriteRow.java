package com.chengming.med.domain.personal;

import java.time.LocalDateTime;


public record FavoriteRow(long id, String targetType, long targetId, LocalDateTime createdAt) {
}
