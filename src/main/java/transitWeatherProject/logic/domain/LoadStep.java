package transitWeatherProject.logic.domain;

/**
 * One piece of a load, run on its own.
 */
public sealed interface LoadStep permits LoadTableStep, ForeignKeyCleanupStep, IndexStep {
}
