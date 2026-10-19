/**
 * The mod's GameTest harness: test methods ({@link com.richardsenger.piratesnships.core.gametest.ModGameTest}), their
 * registration ({@link com.richardsenger.piratesnships.core.gametest.ModGameTests}), templates, the grid layout
 * ({@link com.richardsenger.piratesnships.core.gametest.GameTestGrid}) and config overrides
 * ({@link com.richardsenger.piratesnships.core.gametest.ConfigOverrides}).
 *
 * <h2>Batches (TST2)</h2>
 * Vanilla runs the tests of one batch at the same time, each in its own grid cell, and the batches one after another;
 * the suite's time follows the number of batches. Test classes declare a batch as before ({@code @ModGameTest(batch =
 * ...)}, the {@code pirates_n_ships_config_<module>_<what>} convention for tests that override config), but the batch a
 * test finally runs in is decided centrally when it is registered
 * ({@link com.richardsenger.piratesnships.core.gametest.BatchGrouping}):
 * <ol>
 *     <li>Tests listed in {@link com.richardsenger.piratesnships.core.gametest.IsolatedTests} (whole classes or single
 *     methods, each with its reason: ships, voyages, squads, structures, level-wide state, mobs with AI) keep their
 *     declared batch.</li>
 *     <li>The test's bytecode is read before it runs
 *     ({@link com.richardsenger.piratesnships.core.gametest.OverrideScan}). A test whose config overrides are not
 *     constants at its start, or that sets the clock, the weather or a game rule, keeps its declared batch.</li>
 *     <li>A test that overrides config joins the tests that override exactly the same values the same way
 *     ({@code pirates_n_ships_config_set_*}).</li>
 *     <li>Every other test joins its module's batch ({@code pirates_n_ships_group_<module>_<part>}).</li>
 * </ol>
 * Shared batches hold at most 40 tests ({@code -Dpirates_n_ships.gametest.batch_cap}). A test that overrides config in
 * a shared batch in a way the scan did not predict fails with a message naming the fix.
 * {@code -Dpirates_n_ships.gametest.grouping=false} puts every test back into its declared batch. Scoped runs
 * ({@code pirates_n_ships.gametest.only}) group the same way. Each test logs its origin and batch when it starts
 * ({@code GameTest origin ...}). Measurements: {@code docs/audit/gametest-batches.md}, {@code tools/gametest_batches.py}.
 *
 * <p>For a new test: share by default (no own batch needed); if it must run alone, declare a batch of its own and add
 * it to {@code IsolatedTests} with the reason. Never pin absolute positions.
 */
package com.richardsenger.piratesnships.core.gametest;
