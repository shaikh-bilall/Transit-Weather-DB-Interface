package transitWeatherProject.logic.domain;

/**
 * One piece of a load that runs as its own call, so progress can be shown between
 * pieces. Tables load parents first; rows that still break a foreign key are removed
 * once every table is in; indexes and statistics are built last.
 */
public sealed interface LoadStep permits LoadTableStep, ForeignKeyCleanupStep, IndexStep {
}
