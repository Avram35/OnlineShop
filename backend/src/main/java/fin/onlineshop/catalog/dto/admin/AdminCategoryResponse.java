package fin.onlineshop.catalog.dto.admin;

import fin.onlineshop.catalog.entity.Category;

public record AdminCategoryResponse(Integer id, String name, Integer parentId) {

    public static AdminCategoryResponse of(Category category)
    {
        Integer parentId = category.getParent() == null ? null : category.getParent().getId();
        return new AdminCategoryResponse(category.getId(), category.getName(), parentId);
    }
}
