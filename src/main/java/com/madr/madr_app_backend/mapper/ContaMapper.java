package com.madr.madr_app_backend.mapper;

import com.madr.madr_app_backend.dto.ContaResponse;
import com.madr.madr_app_backend.model.Conta;
import org.mapstruct.Mapper;

@Mapper
public interface ContaMapper {
    ContaResponse toResponse(Conta conta);
}
