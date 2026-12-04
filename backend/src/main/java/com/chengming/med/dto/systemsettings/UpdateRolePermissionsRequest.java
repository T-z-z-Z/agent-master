package com.chengming.med.dto.systemsettings;

import java.util.List;


public record UpdateRolePermissionsRequest(List<String> permissions) {
}
