package com.prova.scoring;

import java.util.Map;

/**
 * The single highlighted fix (SPEC 5). The text is rendered on the device from {@code code} and
 * {@code params}, because all user-facing text lives in the app's translation file.
 */
public record PriorityFix(Criterion criterion, String code, Map<String, Object> params) {
}
