package com.madr.madr_app_backend.mapper;

import com.madr.madr_app_backend.dto.RomancistaRequest;
import com.madr.madr_app_backend.dto.RomancistaResponse;
import com.madr.madr_app_backend.model.Romancista;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper
public interface RomancistaMapper {
    RomancistaResponse toResponse(Romancista romancista);

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "livros", ignore = true)
    Romancista toEntity(RomancistaRequest request);
}
