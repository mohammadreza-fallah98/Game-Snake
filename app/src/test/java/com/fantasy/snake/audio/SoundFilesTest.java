package com.fantasy.snake.audio;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Files;
import java.nio.file.Paths;

import org.junit.Test;

public class SoundFilesTest {
    /** SoundPool بیش از این مقدار صدای بازشده را نگه نمی‌دارد. */
    private static final int SOUND_POOL_LIMIT = 1024 * 1024;

    @Test
    public void everySound_isAudibleUnclippedMonoPcmThatFitsSoundPool() throws IOException {
        for (String name : new String[]{"music", "eat", "golden", "bonus", "crash", "magic", "hurt", "boom", "shield", "ghost", "prize", "dash", "brake", "hiss", "fanfare", "tick", "growl", "chomp"}) {
            ByteBuffer wav = load(name);
            assertEquals(name + " channels", 1, wav.getShort(22));
            assertEquals(name + " bits", 16, wav.getShort(34));
            assertTrue(name + " size", wav.capacity() - 44 < SOUND_POOL_LIMIT);
            int peak = 0;
            for (int at = 44; at + 1 < wav.capacity(); at += 2) peak = Math.max(peak, Math.abs(wav.getShort(at)));
            assertTrue(name + " peak " + peak, peak > 8000 && peak < 32767);
        }
    }

    @Test
    public void music_loopsWithoutAJump() throws IOException {
        ByteBuffer wav = load("music");
        int jump = Math.abs(wav.getShort(44) - wav.getShort(wav.capacity() - 2));
        assertTrue("jump at the loop point " + jump, jump < 4000);
    }

    private static ByteBuffer load(String name) throws IOException {
        byte[] bytes = Files.readAllBytes(Paths.get("src/main/res/raw/" + name + ".wav"));
        return ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN);
    }
}
