package com.bluemoon.residence.service;

import com.bluemoon.common.exception.ApiException;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Shared pagination, sort whitelist and LIKE-pattern escaping helpers for residence list queries.
 */
final class ResidenceQuerySupport {

    private ResidenceQuerySupport() {
    }

    static Pageable normalizePageable(
            Pageable pageable,
            Set<String> allowed,
            Set<String> ignoreCaseAllowed,
            String defaultField,
            Map<String, String> propertyMapping
    ) {
        return normalizePageable(
                pageable,
                allowed,
                ignoreCaseAllowed,
                defaultField,
                Sort.Direction.ASC,
                propertyMapping
        );
    }

    static Pageable normalizePageable(
            Pageable pageable,
            Set<String> allowed,
            Set<String> ignoreCaseAllowed,
            String defaultField,
            Sort.Direction defaultDirection,
            Map<String, String> propertyMapping
    ) {
        Sort clientSort = pageable.getSort();
        List<Sort.Order> mappedOrders = new ArrayList<>();
        for (Sort.Order order : clientSort) {
            String property = order.getProperty();
            if (!allowed.contains(property)) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR", "Dữ liệu không hợp lệ");
            }
            if (order.isIgnoreCase() && !ignoreCaseAllowed.contains(property)) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR", "Dữ liệu không hợp lệ");
            }
            String mappedProperty = propertyMapping.getOrDefault(property, property);
            mappedOrders.add(order.withProperty(mappedProperty));
        }
        Sort baseSort = mappedOrders.isEmpty()
                ? Sort.by(new Sort.Order(defaultDirection, propertyMapping.getOrDefault(defaultField, defaultField)))
                : Sort.by(mappedOrders);
        Sort effectiveSort = baseSort.and(Sort.by(new Sort.Order(defaultDirection, "id")));
        if (pageable.isUnpaged()) {
            return Pageable.unpaged(effectiveSort);
        }
        return PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), effectiveSort);
    }

    static String toLikePattern(String keyword) {
        if (keyword == null) {
            return null;
        }
        String trimmed = keyword.trim();
        if (trimmed.isEmpty()) {
            return null;
        }
        String escaped = trimmed
                .replace("\\", "\\\\")
                .replace("%", "\\%")
                .replace("_", "\\_");
        return "%" + escaped + "%";
    }
}
