package com.bitwig.extensions.controllers.oxi.e16;

import com.bitwig.extension.api.PlatformType;
import com.bitwig.extension.controller.AutoDetectionMidiPortNamesList;
import com.bitwig.extension.controller.ControllerExtensionDefinition;
import com.bitwig.extension.controller.ControllerIcon;
import com.bitwig.extension.controller.api.ControllerHost;

import java.util.UUID;

public class OxiE16ExtensionDefinition extends ControllerExtensionDefinition {
    private static final UUID DRIVER_ID = UUID.fromString("037356ed-97bd-4e9b-b094-b7cb2d297541");

    public OxiE16ExtensionDefinition() {
    }

    @Override
    public String getAuthor() {
        return "Bitwig";
    }

    @Override
    public String getVersion() {
        return "0.9";
    }

    @Override
    public String getHardwareVendor() {
        return "OXI";
    }

    @Override
    public int getRequiredAPIVersion() {
        return 26;
    }

    @Override
    public int getNumMidiInPorts() {
        return 1;
    }

    @Override
    public int getNumMidiOutPorts() {
        return 1;
    }

    @Override
    public String getName() {
        return "E16";
    }

    @Override
    public UUID getId() {
        return DRIVER_ID;
    }

    @Override
    public boolean isUsingBetaAPI() {
        return true;
    }

    @Override
    public ControllerIcon getIcon() {
        return ControllerIcon.PADS;
    }

    @Override
    public String getHardwareModel() {
        return "E16";
    }

    @Override
    public String getHelpFilePath() {
        return "Controllers/Oxi/OXI E16.pdf";
    }

    @Override
    public String getSupportFolderPath() {
        return "Controllers/Oxi/scenes";
    }

    @Override
    public void listAutoDetectionMidiPortNames(final AutoDetectionMidiPortNamesList list,
                                               final PlatformType platformType) {
        if (platformType == PlatformType.WINDOWS) {
            list.add(new String[]{"OXI E16"}, new String[]{"OXI E16"});
        } else if (platformType == PlatformType.MAC) {
            // German
            list.add(new String[]{"OXI E16 Anschluss 1"}, new String[]{"OXI E16 Anschluss 1"});
            // English (also covers FR, PL, SV, NO, DA)
            list.add(new String[]{"OXI E16 Port 1"}, new String[]{"OXI E16 Port 1"});
            // Spanish
            list.add(new String[]{"OXI E16 Puerto 1"}, new String[]{"OXI E16 Puerto 1"});
            // Portuguese / Italian
            list.add(new String[]{"OXI E16 Porta 1"}, new String[]{"OXI E16 Porta 1"});
            // Dutch
            list.add(new String[]{"OXI E16 Poort 1"}, new String[]{"OXI E16 Poort 1"});
            // Finnish
            list.add(new String[]{"OXI E16 Portti 1"}, new String[]{"OXI E16 Portti 1"});
            // Russian
            list.add(new String[]{"OXI E16 Порт 1"}, new String[]{"OXI E16 Порт 1"});
            // Japanese
            list.add(new String[]{"OXI E16 ポート 1"}, new String[]{"OXI E16 ポート 1"});
            // Chinese Simplified
            list.add(new String[]{"OXI E16 端口 1"}, new String[]{"OXI E16 端口 1"});
            // Chinese Traditional
            list.add(new String[]{"OXI E16 連接埠 1"}, new String[]{"OXI E16 連接埠 1"});
            // Korean
            list.add(new String[]{"OXI E16 포트 1"}, new String[]{"OXI E16 포트 1"});
        } else if (platformType == PlatformType.LINUX) {
            list.add(new String[]{"OXI E16"}, new String[]{"OXI E16"});
        }
    }

    @Override
    public OxiE16ControlExtension createInstance(final ControllerHost host) {
        return new OxiE16ControlExtension(this, host);
    }
}
