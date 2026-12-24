package andromedvn.logscoped.ui

import andromedvn.logscoped.recordings.RecordingState
import kotlin.test.Test
import kotlin.test.assertEquals

class RecordingActionsTest {
    @Test
    fun `active recording offers stop and save instead of a dead export path`() {
        assertEquals(
            listOf(RecordingAction.STOP_SAVE, RecordingAction.DELETE),
            availableRecordingActions(RecordingState.RECORDING),
        )
    }

    @Test
    fun `completed and partial recordings offer both export formats`() {
        for (state in listOf(RecordingState.SAVED, RecordingState.PARTIAL)) {
            assertEquals(
                listOf(RecordingAction.EXPORT_LOG, RecordingAction.EXPORT_ZIP, RecordingAction.DELETE),
                availableRecordingActions(state),
            )
        }
    }
}
