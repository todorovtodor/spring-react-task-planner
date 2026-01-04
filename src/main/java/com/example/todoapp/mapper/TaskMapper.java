package com.example.todoapp.mapper;

import org.mapstruct.Mapper;
import org.mapstruct.factory.Mappers;
import com.example.todoapp.dto.TaskDto;
import com.example.todoapp.model.Task;

@Mapper(componentModel = "spring")
public interface TaskMapper {
    TaskMapper INSTANCE = Mappers.getMapper(TaskMapper.class);

    TaskDto toDto(Task task);
    Task toEntity(TaskDto dto);
}