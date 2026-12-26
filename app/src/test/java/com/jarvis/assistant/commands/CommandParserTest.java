package com.jarvis.assistant.commands;

import org.junit.Test;

import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class CommandParserTest {
    @Test
    public void parsesOnlyAllowlistedAppLaunches() {
        AssistantCommand command = CommandParser.parse("open youtube");

        assertEquals(AssistantCommand.Type.OPEN_APP, command.getType());
        assertEquals(AssistantCommand.Target.YOUTUBE, command.getTarget());
        assertTrue(command.isSupported());
    }

    @Test
    public void routesOpenYoutubeToDeviceCommandHandlerInsteadOfChatHandler() {
        AtomicReference<AssistantCommand> executedCommand = new AtomicReference<>();
        AtomicInteger chatRequests = new AtomicInteger();

        AssistantRequestRouter.dispatch(
                "open youtube",
                executedCommand::set,
                message -> chatRequests.incrementAndGet()
        );

        assertEquals(AssistantCommand.Type.OPEN_APP, executedCommand.get().getType());
        assertEquals(AssistantCommand.Target.YOUTUBE, executedCommand.get().getTarget());
        assertEquals(0, chatRequests.get());
    }

    @Test
    public void rejectsAppNamesOutsideTheLaunchAllowlist() {
        AssistantCommand command = CommandParser.parse("Open WhatsApp");

        assertEquals(AssistantCommand.Type.UNSUPPORTED, command.getType());
        assertFalse(command.isSupported());
    }

    @Test
    public void parsesFlashlightAndRequiresConfirmation() {
        AssistantCommand command = CommandParser.parse("Turn the flashlight on");

        assertEquals(AssistantCommand.Type.SET_FLASHLIGHT, command.getType());
        assertTrue(command.isEnabled());
        assertTrue(command.requiresConfirmation());
    }

    @Test
    public void parsesBatteryStatusQuery() {
        AssistantCommand command = CommandParser.parse("What's my battery level?");

        assertEquals(AssistantCommand.Type.READ_BATTERY, command.getType());
        assertFalse(command.requiresConfirmation());
    }

    @Test
    public void parsesMediaVolumeAdjustmentAndRequiresConfirmation() {
        AssistantCommand command = CommandParser.parse("Turn up the volume");

        assertEquals(AssistantCommand.Type.ADJUST_VOLUME, command.getType());
        assertEquals(1, command.getVolumeAdjustment());
        assertTrue(command.requiresConfirmation());
    }

    @Test
    public void parsesApprovedWifiSettingsIntent() {
        AssistantCommand command = CommandParser.parse("Open Wi-Fi settings");

        assertEquals(AssistantCommand.Type.OPEN_SETTINGS, command.getType());
        assertEquals(AssistantCommand.Target.WIFI_SETTINGS, command.getTarget());
    }

    @Test
    public void rejectsUnsupportedDeviceActionsWithoutSendingThemToGemini() {
        AssistantCommand command = CommandParser.parse("Turn on Bluetooth");

        assertEquals(AssistantCommand.Type.UNSUPPORTED, command.getType());
        assertFalse(command.isSupported());
    }

    @Test
    public void leavesOrdinaryConversationForGemini() {
        assertNull(CommandParser.parse("Tell me how Bluetooth works."));
    }
}
