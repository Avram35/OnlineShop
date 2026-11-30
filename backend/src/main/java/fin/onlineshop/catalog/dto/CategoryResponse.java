package fin.onlineshop.catalog.dto;

import java.util.List;

// Stablo kategorija: { "id": 4, "name": "Audio", "children": [ { "id": 6, "name": "Slušalice", "children": [] } ] }
public record CategoryResponse(Integer id, String name, List<CategoryResponse> children) {
}
