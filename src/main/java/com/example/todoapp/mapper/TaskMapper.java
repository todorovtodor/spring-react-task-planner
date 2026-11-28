package com.example.todoapp.mapper;

import com.example.todoapp.dto.TaskDto;
import com.example.todoapp.model.Task;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring")
public interface TaskMapper {

    TaskDto toDto(Task task);

    /** id, owner and calendar link are server-controlled and must never come from the client. */
    @Mapping(target = "id", ignore = true)
    @Mapping(target = "user", ignore = true)
    @Mapping(target = "calendarEventId", ignore = true)
    Task toEntity(TaskDto dto);
}
