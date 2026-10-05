package com.arivoliacademy.ecommerce.application;

import com.arivoliacademy.ecommerce.domain.entity.CategoryEntity;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * In-memory view of one or more tenants' category trees, used to derive depth, path and counts
 * without per-row queries. Tenant taxonomies are small (hundreds of rows), so loading them whole is cheap.
 */
final class CategoryCatalog {

    private static final String PATH_SEPARATOR = " / ";

    private final Map<String, CategoryEntity> byId;
    private final Map<String, List<CategoryEntity>> childrenByParent;
    private final Map<String, Long> productCounts;

    CategoryCatalog(List<CategoryEntity> categories, Map<String, Long> productCounts) {
        this.byId = categories.stream().collect(Collectors.toMap(CategoryEntity::getId, Function.identity()));
        this.childrenByParent = categories.stream()
                .collect(Collectors.groupingBy(category -> Objects.requireNonNullElse(category.getParentId(), ""), Collectors.toList()));
        this.productCounts = productCounts;
    }

    CategoryEntity byId(String id) {
        return byId.get(id);
    }

    List<CategoryEntity> children(String parentId) {
        return childrenByParent.getOrDefault(Objects.requireNonNullElse(parentId, ""), List.of());
    }

    long productCount(String categoryId) {
        return productCounts.getOrDefault(categoryId, 0L);
    }

    /** 1 for a top-level category. */
    int depth(CategoryEntity category) {
        return ancestorsAndSelf(category).size();
    }

    String path(CategoryEntity category) {
        return ancestorsAndSelf(category).stream().map(CategoryEntity::getName).collect(Collectors.joining(PATH_SEPARATOR));
    }

    /** True when {@code candidate} is {@code categoryId} itself or sits anywhere below it. */
    boolean isSelfOrDescendant(CategoryEntity candidate, String categoryId) {
        return ancestorsAndSelf(candidate).stream().anyMatch(node -> node.getId().equals(categoryId));
    }

    /** Levels in the subtree rooted at {@code category}, counting the category itself (a leaf is 1). */
    int subtreeHeight(CategoryEntity category) {
        int height = 0;
        List<CategoryEntity> level = List.of(category);
        Set<String> visited = new HashSet<>();
        while (!level.isEmpty()) {
            height++;
            List<CategoryEntity> next = new ArrayList<>();
            for (CategoryEntity node : level) {
                if (visited.add(node.getId())) {
                    next.addAll(children(node.getId()));
                }
            }
            level = next;
        }
        return height;
    }

    /** Root first; stops on a missing or repeated parent so corrupt data cannot loop forever. */
    private List<CategoryEntity> ancestorsAndSelf(CategoryEntity category) {
        LinkedList<CategoryEntity> chain = new LinkedList<>();
        Set<String> visited = new HashSet<>();
        CategoryEntity current = category;
        while (current != null && visited.add(current.getId())) {
            chain.addFirst(current);
            current = current.getParentId() != null ? byId.get(current.getParentId()) : null;
        }
        return chain;
    }
}
