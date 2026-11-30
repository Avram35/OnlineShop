package fin.onlineshop.catalog.dto;

import java.util.List;

// Karakteristike za filtere, grupisane po nazivu:
// { "name": "RAM", "values": [ { "id": 5, "value": "8 GB" }, { "id": 6, "value": "16 GB" } ] }
public record AttributeGroupResponse(String name, List<Value> values) {

    public record Value(Integer id, String value) {}
}
