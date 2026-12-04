package com.chengming.med.dto.systemsettings;

import java.util.List;


public record RolePermissionView(long id, String code, String name, List<String> permissions) {
}
