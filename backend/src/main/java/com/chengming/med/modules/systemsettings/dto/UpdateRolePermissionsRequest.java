package com.chengming.med.modules.systemsettings.dto;

import java.util.List;

public record UpdateRolePermissionsRequest(List<String> permissions) {
}
