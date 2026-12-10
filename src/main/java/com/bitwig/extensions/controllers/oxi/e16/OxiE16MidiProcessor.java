package com.bitwig.extensions.controllers.oxi.e16;

import java.util.ArrayList;
import java.util.List;
import java.util.function.IntConsumer;

import com.bitwig.extension.controller.api.ControllerHost;
import com.bitwig.extension.controller.api.HardwareActionBindable;
import com.bitwig.extension.controller.api.MidiIn;
import com.bitwig.extension.controller.api.MidiOut;
import com.bitwig.extension.controller.api.NoteInput;
import com.bitwig.extension.controller.api.RelativeHardwarControlBindable;
import com.bitwig.extension.controller.api.RelativeHardwareValueMatcher;
import com.bitwig.extensions.controllers.oxi.e16.display.OxiScreen;
import com.bitwig.extensions.controllers.oxi.e16.display.OxiStaticImages;
import com.bitwig.extensions.controllers.oxi.e16.led.OxiRgbColor;
import com.bitwig.extensions.framework.values.Midi;

public class OxiE16MidiProcessor {
    
    private final static byte[] OXI_E16_HEADER_BYTE = {(byte) 0xF0, 0x00, 0x21, 0x5B, 0x02, 0x01};
    private final static String SYSEX_CONNECT_RESPONSE = "f000215b02010653f7";
    
    private final NoteInput noteInput;
    private final ControllerHost host;
    private final MidiIn midiIn;
    private final MidiOut midiOut;
    private final byte[] singleLedUpdate = new byte[OXI_E16_HEADER_BYTE.length + 3 + 6];
    private final byte[] singleBlockLedUpdate = new byte[OXI_E16_HEADER_BYTE.length + 3 + 8];
    private final byte[] blockDisplayUpdate = new byte[OXI_E16_HEADER_BYTE.length + 3 + 1172];
    private final byte[] blockEnterRemoteMode = new byte[OXI_E16_HEADER_BYTE.length + 3];
    private final byte[] blockExitRemoteMode = new byte[OXI_E16_HEADER_BYTE.length + 3];
    private final OxiScreen screen;
    private long startUpTime = 0;
    private final List<IntConsumer> pingListeners = new ArrayList<>();
    private int pingCounter = 0;
    private boolean dawModeActive = false;
    private boolean firstInit = true;
    private List<Runnable> restoreModeListeners = new ArrayList<>();
    
    public OxiE16MidiProcessor(final ControllerHost host) {
        this.host = host;
        this.midiIn = host.getMidiInPort(0);
        noteInput = midiIn.createNoteInput("MIDI", "89????", "99????", "A9????", "B1????", "B2????");
        noteInput.setShouldConsumeEvents(false);
        this.midiOut = host.getMidiOutPort(0);
        this.midiIn.setSysexCallback(this::handleSysEx);
        this.midiIn.setMidiCallback(this::handleMidiIn);
        screen = new OxiScreen(this);
        initSysExBlock(blockDisplayUpdate, 0x2);
        initSysExBlock(blockEnterRemoteMode, 0x55);
        initSysExBlock(blockExitRemoteMode, 0x0);
        initSysExBlock(singleBlockLedUpdate, 0x4);
        initSysExBlock(singleLedUpdate, 0x1);
    }
    
    public void addPingListener(IntConsumer listeners) {
        pingListeners.add(listeners);
    }
    
    public ControllerHost getHost() {
        return host;
    }
    
    private void initStage() {
        if (firstInit) {
            screen.clearScreen();
            screen.setImage(OxiStaticImages.BITWIG_LOGO);
            screen.update();
            startUpTime = System.currentTimeMillis();
            host.scheduleTask(this::startupPhase, 50);
            firstInit = false;
        } else {
            OxiE16ControlExtension.println(" UPDATE > ");
            host.scheduleTask(() -> screen.update(), 50);
        }
    }
    
    private void startupPhase() {
        if (System.currentTimeMillis() - startUpTime < 1000) {
            host.scheduleTask(this::startupPhase, 50);
        } else {
            handlePing();
        }
    }
    
    private void handlePing() {
        screen.ping();
        for (int i = 0; i < pingListeners.size(); i++) {
            pingListeners.get(i).accept(pingCounter);
        }
        pingCounter++;
        host.scheduleTask(this::handlePing, 50);
    }
    
    /**
     * @return the note input, notes sent to it reach the selected track like notes played on a keyboard
     */
    public NoteInput getNoteInput() {
        return noteInput;
    }
    
    public MidiIn getMidiIn() {
        return midiIn;
    }
    
    public RelativeHardwareValueMatcher createEncoderMatcher(int ccNr) {
        return midiIn.createRelative2sComplementCCValueMatcher(0, ccNr, 200);
    }
    
    public RelativeHardwarControlBindable createIncHandler(IntConsumer action) {
        final HardwareActionBindable incAction = host.createAction(() -> action.accept(1), () -> "+");
        final HardwareActionBindable decAction = host.createAction(() -> action.accept(-1), () -> "-");
        return host.createRelativeHardwareControlStepTarget(incAction, decAction);
    }
    
    public OxiScreen getScreen() {
        return screen;
    }
    
    public String toSysexStr(byte[] data) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < data.length; i++) {
            sb.append("%02X ".formatted(data[i]));
        }
        return sb.toString();
    }
    
    public void init() {
        midiOut.sendSysex(blockEnterRemoteMode);
    }
    
    public void exit() {
        midiOut.sendSysex(blockExitRemoteMode);
    }
    
    private void handleMidiIn(final int status, final int data1, final int data2) {
        OxiE16ControlExtension.println(" MIDI in %02X %02X %02X", status, data1, data2);
        // host.scheduleTask(
        if (status == 0x90 && data1 == 24 && data2 == 127) {
            
            returnToDawMode();
        }
    }
    
    private void handleSysEx(String data) {
        OxiE16ControlExtension.println("SYSEX: " + data);
        if (SYSEX_CONNECT_RESPONSE.equals(data)) {
            initStage();
            dawModeActive = true;
        }
    }
    
    public void addRestoreModeListener(Runnable listener) {
        restoreModeListeners.add(listener);
    }
    
    public void returnToDawMode() {
        if (!dawModeActive) {
            OxiE16ControlExtension.println(" BACK TO DAW");
            midiOut.sendSysex(blockEnterRemoteMode);
            restoreModeListeners.forEach(Runnable::run);
        }
    }
    
    public void exitDawMode() {
        midiOut.sendSysex(blockExitRemoteMode);
        dawModeActive = false;
    }
    
    public void updateEncoderColor(int index, int ledIndex, OxiRgbColor color) {
        byte[] raw = new byte[5];
        raw[0] = (byte) index;
        raw[1] = (byte) ledIndex;
        raw[2] = (byte) color.getRed();
        raw[3] = (byte) color.getGreen();
        raw[4] = (byte) color.getBlue();
        sevenBitPack(raw, raw.length, singleLedUpdate, OXI_E16_HEADER_BYTE.length + 2);
        midiOut.sendSysex(singleLedUpdate);
    }
    
    /**
     * Pack raw 8-bit bytes into 7-bit SysEx safe format.
     * Every 7 input bytes become 8 output bytes:
     * - First byte holds the MSBs of the following 7 bytes
     * - Followed by the 7 bytes each masked to 0x7F
     */
    private int sevenBitPack(byte[] src, int srcLen, byte[] dst, int dstOffset) {
        int srcPos = 0;
        int dstPos = dstOffset;
        
        while (srcPos < srcLen) {
            int chunkSize = Math.min(7, srcLen - srcPos);
            int msbByte = 0;
            
            // Collect MSBs from each byte in this chunk
            for (int i = 0; i < chunkSize; i++) {
                if ((src[srcPos + i] & 0x80) != 0) {
                    msbByte |= (1 << i);
                }
            }
            
            dst[dstPos++] = (byte) msbByte;
            
            // Write low 7 bits of each byte
            for (int i = 0; i < chunkSize; i++) {
                dst[dstPos++] = (byte) (src[srcPos + i] & 0x7F);
            }
            
            srcPos += chunkSize;
        }
        
        return dstPos; // returns end position
    }
    
    public void updateEncoderPattern(byte[] patternData) {
        int packedLength = packedLength(patternData.length);
        final byte[] singleLedUpdate = new byte[OXI_E16_HEADER_BYTE.length + 3 + packedLength];
        initSysExBlock(singleLedUpdate, 0x1);
        sevenBitPack(patternData, patternData.length, singleLedUpdate, OXI_E16_HEADER_BYTE.length + 2);
        midiOut.sendSysex(singleLedUpdate);
    }
    
    private static int packedLength(int rawLength) {
        int fullChunks = rawLength / 7;
        int remainder = rawLength % 7;
        return fullChunks * 8 + (remainder > 0 ? remainder + 1 : 0);
    }
    
    public void initSysExBlock(byte[] data, int cmdId) {
        System.arraycopy(OXI_E16_HEADER_BYTE, 0, data, 0, OXI_E16_HEADER_BYTE.length);
        data[OXI_E16_HEADER_BYTE.length] = 0x6;
        data[OXI_E16_HEADER_BYTE.length + 1] = (byte) cmdId;
        data[data.length - 1] = (byte) 0xF7;
    }
    
    public void updateEncoderRing(int index, OxiRgbColor color, int ringAmount, boolean bipolar) {
        final byte[] data = asData(index, color, ringAmount, bipolar);
        sevenBitPack(data, data.length, singleBlockLedUpdate, OXI_E16_HEADER_BYTE.length + 2);
        midiOut.sendSysex(singleBlockLedUpdate);
    }
    
    public byte[] asData(int index, OxiRgbColor color, int ringAmount, boolean bipolar) {
        byte[] raw = new byte[7];
        int ringMSB = (ringAmount >> 7) & 0x7F;
        int ringLSB = ringAmount & 0x7F;
        raw[0] = (byte) (index & 0x0F);        // Encoder index 0-15
        raw[1] = (byte) (color.getRed() & 0x7F);          // R 0-127
        raw[2] = (byte) (color.getGreen() & 0x7F);        // G 0-127
        raw[3] = (byte) (color.getBlue() & 0x7F);         // B 0-127
        raw[4] = (byte) ringMSB;               // Ring amount MSB
        raw[5] = (byte) ringLSB;               // Ring amount LSB
        raw[6] = (byte) (bipolar ? 0x01 : 0x00); // Bipolar flag
        return raw;
    }
    
    public void updateEncoderRing(int index, OxiRgbColor color) {
        final byte[] data = asData(index, color, 16383, false);
        sevenBitPack(data, data.length, singleBlockLedUpdate, OXI_E16_HEADER_BYTE.length + 2);
        midiOut.sendSysex(singleBlockLedUpdate);
    }
    
    /**
     * Send the full 128x64 monochrome framebuffer to the OLED display.
     *
     * @param pixels 1024 bytes in SSD1306 page/column format
     */
    public void updateDisplay(byte[] pixels) {
        assert pixels.length == 1024;
        sevenBitPack(pixels, 1024, blockDisplayUpdate, OXI_E16_HEADER_BYTE.length + 2);
        midiOut.sendSysex(blockDisplayUpdate);
    }
    
    public void sendMidiCc(final int channel, final int index, final int val) {
        midiOut.sendMidi(Midi.CC | channel, index, val);
    }
    
}

