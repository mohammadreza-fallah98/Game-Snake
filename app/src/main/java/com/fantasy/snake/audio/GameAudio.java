package com.fantasy.snake.audio;

import android.content.Context;
import android.media.AudioAttributes;
import android.media.SoundPool;

import com.fantasy.snake.R;
import com.fantasy.snake.scene.SoundCues;

import java.util.EnumMap;
import java.util.Map;

/** پخش جلوه‌ها و موسیقی تکرارشونده. فقط از رشته‌ی UI صدا زده شود. */
public final class GameAudio {
    private static final float MUSIC_VOLUME = 0.5f;
    private static final int MUSIC_PRIORITY = 2;

    private final SoundPool pool;
    private final Map<SoundCues.Sound, Integer> effects = new EnumMap<>(SoundCues.Sound.class);
    private int musicSample;
    private boolean musicLoaded;
    private int musicStream;
    private boolean musicWanted;
    private float musicRate = 1f;
    private boolean muted;
    /** صدایی که بعد از رفتن برنامه به پس‌زمینه بارگذاری شود نباید پخش را شروع کند. */
    private boolean paused;

    public GameAudio(Context context, boolean muted) {
        this.muted = muted;
        AudioAttributes attributes = new AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build();
        pool = new SoundPool.Builder().setMaxStreams(6).setAudioAttributes(attributes).build();
        pool.setOnLoadCompleteListener((loader, sample, status) -> {
            if (status == 0 && sample == musicSample) {
                musicLoaded = true;
                applyMusic();
            }
        });
        musicSample = pool.load(context, R.raw.music, 1);
        effects.put(SoundCues.Sound.EAT, pool.load(context, R.raw.eat, 1));
        effects.put(SoundCues.Sound.GOLDEN, pool.load(context, R.raw.golden, 1));
        effects.put(SoundCues.Sound.BONUS, pool.load(context, R.raw.bonus, 1));
        effects.put(SoundCues.Sound.CRASH, pool.load(context, R.raw.crash, 1));
        effects.put(SoundCues.Sound.MAGIC, pool.load(context, R.raw.magic, 1));
        effects.put(SoundCues.Sound.HURT, pool.load(context, R.raw.hurt, 1));
        effects.put(SoundCues.Sound.BOOM, pool.load(context, R.raw.boom, 1));
        effects.put(SoundCues.Sound.SHIELD, pool.load(context, R.raw.shield, 1));
        effects.put(SoundCues.Sound.GHOST, pool.load(context, R.raw.ghost, 1));
        effects.put(SoundCues.Sound.PRIZE, pool.load(context, R.raw.prize, 1));
        effects.put(SoundCues.Sound.DASH, pool.load(context, R.raw.dash, 1));
        effects.put(SoundCues.Sound.BRAKE, pool.load(context, R.raw.brake, 1));
        effects.put(SoundCues.Sound.HISS, pool.load(context, R.raw.hiss, 1));
        effects.put(SoundCues.Sound.FANFARE, pool.load(context, R.raw.fanfare, 1));
        effects.put(SoundCues.Sound.TICK, pool.load(context, R.raw.tick, 1));
        effects.put(SoundCues.Sound.GROWL, pool.load(context, R.raw.growl, 1));
        effects.put(SoundCues.Sound.CHOMP, pool.load(context, R.raw.chomp, 1));
    }

    public void play(SoundCues.Sound sound) {
        Integer sample = effects.get(sound);
        if (!muted && sample != null) pool.play(sample, 1f, 1f, 1, 0, 1f);
    }

    /** موسیقی خواسته‌شده را نگه می‌دارد؛ پس از بارگذاری یا وصل شدن صدا هم اعمال می‌شود. */
    public void music(boolean wanted, float rate) {
        musicWanted = wanted;
        musicRate = rate;
        applyMusic();
    }

    private void applyMusic() {
        boolean shouldPlay = musicWanted && !muted && !paused && musicLoaded;
        if (shouldPlay && musicStream == 0) {
            musicStream = pool.play(musicSample, MUSIC_VOLUME, MUSIC_VOLUME, MUSIC_PRIORITY, -1, musicRate);
        } else if (shouldPlay) {
            pool.setRate(musicStream, musicRate);
        } else if (musicStream != 0 && !paused) {
            pool.stop(musicStream);
            musicStream = 0;
        }
    }

    public boolean isMuted() {
        return muted;
    }

    public void setMuted(boolean value) {
        muted = value;
        applyMusic();
    }

    public void pause() {
        paused = true;
        pool.autoPause();
    }

    public void resume() {
        paused = false;
        if (!muted) pool.autoResume();
        applyMusic();
    }

    public void release() {
        pool.release();
    }
}
