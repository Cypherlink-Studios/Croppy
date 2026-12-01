package dev.darkblade.croppy.core.process;

import dev.darkblade.croppy.api.expression.EvaluationContext;
import dev.darkblade.croppy.api.expression.Expression;
import dev.darkblade.croppy.api.identifier.Key;
import dev.darkblade.croppy.api.process.FailurePolicy;
import dev.darkblade.croppy.api.process.PhaseDefinition;
import dev.darkblade.croppy.api.process.PhaseDisplay;
import dev.darkblade.croppy.api.process.PhaseEffects;
import dev.darkblade.croppy.api.process.PhaseType;
import dev.darkblade.croppy.api.process.ProcessDefinition;
import dev.darkblade.croppy.api.process.ProcessInstance;
import dev.darkblade.croppy.api.process.ProcessState;
import dev.darkblade.croppy.api.recipe.HintDefinition;
import dev.darkblade.croppy.api.recipe.RecipeDefinition;
import dev.darkblade.croppy.api.station.StationDefinition;
import dev.darkblade.croppy.api.station.StationInteractionType;
import dev.darkblade.croppy.api.station.StoredItem;
import dev.darkblade.croppy.api.station.component.ProcessComponent;
import dev.darkblade.croppy.api.station.component.StorageComponent;
import dev.darkblade.croppy.api.world.BlockPosition;
import dev.darkblade.croppy.core.recipe.DefaultRecipeRegistry;
import dev.darkblade.croppy.core.station.DefaultStationInstance;
import dev.darkblade.croppy.core.station.component.DefaultStorageComponent;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class ProcessEngineExplicitRecipeTest {

    @Test
    void explicitRecipeSelectionPreventsAutoStartAndStartsChosenCutInAwaitingInput() {
        DefaultProcessRegistry processRegistry = new DefaultProcessRegistry();
        DefaultRecipeRegistry recipeRegistry = new DefaultRecipeRegistry();

        Key boardKey = Key.of("croppy_cuisine", "cutting_board");
        Key cutProcKey = Key.of("croppy_cuisine", "knife_cut");

        PhaseDefinition knifePhase = new PhaseDefinition(
                "slice", PhaseType.MANUAL_INTERACTION, 0L, 0L,
                Expression.ALWAYS_TRUE, Key.of("croppy_cuisine", "kitchen_knife"), 1,
                FailurePolicy.CANCEL, null, "<gray>Click with knife</gray>",
                PhaseDisplay.DEFAULT, PhaseEffects.EMPTY, false, Map.of()
        );
        processRegistry.register(new ProcessDefinition(
                cutProcKey, "Knife Cut", boardKey, List.of(), Expression.ALWAYS_TRUE,
                List.of(knifePhase), null, null, 1, Map.of()
        ));

        Key beefKey = Key.of("minecraft", "beef");
        Key tiraRecipeKey = Key.of("croppy_cuisine", "cut_tira_asado");
        Key vacioRecipeKey = Key.of("croppy_cuisine", "cut_vacio");

        recipeRegistry.register(new RecipeDefinition(
                tiraRecipeKey, "Tira de Asado", Key.of("croppy_cuisine", "cuts"), boardKey, cutProcKey,
                List.of(StoredItem.of(beefKey, 1, 0)), Key.of("croppy_cuisine", "tira_asado_raw"), 1,
                HintDefinition.DEFAULT, false, List.of(), Map.of()
        ));
        recipeRegistry.register(new RecipeDefinition(
                vacioRecipeKey, "Vacio", Key.of("croppy_cuisine", "cuts"), boardKey, cutProcKey,
                List.of(StoredItem.of(beefKey, 1, 0)), Key.of("croppy_cuisine", "vacio_raw"), 1,
                HintDefinition.DEFAULT, false, List.of(), Map.of()
        ));

        ProcessEngine engine = new ProcessEngine(processRegistry, recipeRegistry);
        StationDefinition boardDef = new StationDefinition(
                boardKey, "Cutting Board", "minecraft:barrier", StationInteractionType.HYBRID,
                2, 1, true, List.of(), Map.of("explicit_recipe_selection", "true")
        );
        DefaultStationInstance board = new DefaultStationInstance(boardKey, BlockPosition.of("world", 0, 64, 0), boardDef);
        DefaultStorageComponent storage = new DefaultStorageComponent(2, 1);
        storage.addInput(StoredItem.of(beefKey, 1, 2));
        board.setComponent(StorageComponent.class, storage);

        // Auto-start must not trigger when explicit_recipe_selection is enabled
        assertFalse(engine.tryStartProcess(board, EvaluationContext.empty()));
        assertTrue(board.getComponent(ProcessComponent.class).isEmpty());

        // Explicit start with non-matching recipe must fail without consuming beef
        assertFalse(engine.tryStartProcess(board, Key.of("croppy_cuisine", "unknown"), EvaluationContext.empty()));
        assertEquals(1, storage.getInputs().size());

        // Explicit start with vacioRecipeKey must consume beef and enter AWAITING_INPUT
        assertTrue(engine.tryStartProcess(board, vacioRecipeKey, EvaluationContext.empty()));
        ProcessInstance active = board.getComponent(ProcessComponent.class).orElseThrow().getActiveProcess().orElseThrow();
        assertEquals(ProcessState.AWAITING_INPUT, active.getState());
        assertEquals(vacioRecipeKey.asString(), active.getContextVariables().get("recipe_key"));
        assertEquals("croppy_cuisine:vacio_raw", active.getContextVariables().get("result_item"));
        assertTrue(storage.getInputs().isEmpty());
    }
}
