package sk.taskmanagement.andrejtoth.task;

import org.springframework.stereotype.Component;
import sk.taskmanagement.andrejtoth.task.dto.TaskResponse;
import sk.taskmanagement.andrejtoth.task.dto.UserSummary;
import sk.taskmanagement.andrejtoth.user.User;

/**
 * Mapovanie entity {@code Task} na {@link TaskResponse}. Ručne, rovnako ako {@code UserMapper}
 * — projekt nepoužíva MapStruct.
 */
@Component
public class TaskMapper {

    public TaskResponse toResponse(Task task) {
        return new TaskResponse(
                task.getId(),
                task.getTitle(),
                task.getDescription(),
                task.getStatus(),
                task.getCreatedAt(),
                task.getUpdatedAt(),
                toSummary(task.getOwner())
        );
    }

    private UserSummary toSummary(User owner) {
        return new UserSummary(owner.getId(), owner.getFirstName(), owner.getSurname());
    }
}
