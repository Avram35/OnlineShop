package fin.onlineshop.catalog.dto;

import fin.onlineshop.catalog.entity.Attribute;

public record AttributeResponse(Integer id, String name, String value) {

    public static AttributeResponse of(Attribute attribute)
    {
        return new AttributeResponse(attribute.getId(), attribute.getName(), attribute.getValue());
    }
}
