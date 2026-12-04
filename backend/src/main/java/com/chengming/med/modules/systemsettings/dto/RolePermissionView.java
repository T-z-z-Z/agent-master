package com.chengming.med.modules.systemsettings.dto;

import java.util.List;

public record RolePermissionView(long id, String code, String name, List<String> permissions) {
}
