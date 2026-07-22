package sk.taskmanagement.andrejtoth.task;

/**
 * Stav úlohy. Rovnako ako {@code Role} sa ukladá ako text, nie ako ordinal —
 * pri ordinali by vloženie novej hodnoty doprostred enumu ticho prepísalo význam
 * už uložených riadkov.
 */
public enum TaskStatus {

    NEW,
    IN_PROGRESS,
    DONE
}
