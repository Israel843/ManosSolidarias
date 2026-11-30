package com.prdev.solidaryhands;

import android.os.Bundle;
import android.util.DisplayMetrics;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.media3.common.MediaItem;
import androidx.media3.common.PlaybackException;
import androidx.media3.common.Player;
import androidx.media3.common.VideoSize;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.ui.PlayerView;

import com.bumptech.glide.Glide;

public class VideoPlayerActivity extends AppCompatActivity {

    public static final String EXTRA_TITLE = "video_title";
    public static final String EXTRA_URL = "video_url";
    public static final String EXTRA_FALLBACK_URL = "video_fallback_url";
    public static final String EXTRA_THUMBNAIL = "video_thumbnail";
    public static final String EXTRA_META = "video_meta";
    public static final String EXTRA_DESCRIPTION = "video_description";
    public static final String EXTRA_CREDIT = "video_credit";

    private PlayerView playerView;
    private FrameLayout videoFrame;
    private ImageView posterView;
    private ImageView playOverlay;
    private ExoPlayer player;
    private boolean usingFallback;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_video_player);
        UiInsets.aplicar(this, R.id.videoPlayerRoot, R.id.videoPlayerRoot, true, true);

        playerView = findViewById(R.id.demoVideoPlayer);
        videoFrame = findViewById(R.id.demoVideoFrame);
        posterView = findViewById(R.id.demoVideoPoster);
        playOverlay = findViewById(R.id.demoVideoPlayOverlay);
        TextView title = findViewById(R.id.demoVideoTitle);
        TextView meta = findViewById(R.id.demoVideoMeta);
        TextView description = findViewById(R.id.demoVideoDescription);
        TextView credit = findViewById(R.id.demoVideoCredit);

        title.setText(getIntent().getStringExtra(EXTRA_TITLE));
        meta.setText(getIntent().getStringExtra(EXTRA_META));
        description.setText(getIntent().getStringExtra(EXTRA_DESCRIPTION));
        credit.setText(getIntent().getStringExtra(EXTRA_CREDIT));

        String thumbnailUrl = getIntent().getStringExtra(EXTRA_THUMBNAIL);
        if (thumbnailUrl == null || thumbnailUrl.isEmpty()) {
            posterView.setImageResource(R.drawable.home_donacion_alimentos);
        } else {
            Glide.with(this)
                    .load(thumbnailUrl)
                    .placeholder(R.drawable.home_donacion_alimentos)
                    .error(R.drawable.home_donacion_alimentos)
                    .into(posterView);
        }

        findViewById(R.id.btnCerrarDemoVideo).setOnClickListener(v -> finish());
    }

    @Override
    protected void onStart() {
        super.onStart();
        String videoUrl = getIntent().getStringExtra(EXTRA_URL);
        if (videoUrl == null || !(videoUrl.startsWith("https://") || videoUrl.startsWith("http://"))) {
            Toast.makeText(this, "El video no tiene una dirección válida.", Toast.LENGTH_LONG).show();
            finish();
            return;
        }

        player = new ExoPlayer.Builder(this).build();
        playerView.setPlayer(player);
        usingFallback = false;
        player.addListener(new Player.Listener() {
            @Override
            public void onPlayerError(PlaybackException error) {
                String fallback = getIntent().getStringExtra(EXTRA_FALLBACK_URL);
                if (!usingFallback && fallback != null && !fallback.isEmpty()) {
                    usingFallback = true;
                    posterView.setVisibility(View.VISIBLE);
                    playOverlay.setVisibility(View.VISIBLE);
                    player.setMediaItem(MediaItem.fromUri(fallback));
                    player.prepare();
                    player.play();
                } else {
                    Toast.makeText(VideoPlayerActivity.this,
                            "No se pudo cargar el video. Revisa tu conexión e inténtalo de nuevo.",
                            Toast.LENGTH_LONG).show();
                }
            }

            @Override
            public void onVideoSizeChanged(VideoSize videoSize) {
                DisplayMetrics metrics = getResources().getDisplayMetrics();
                int maxHeightDp = (int) (metrics.heightPixels / metrics.density * 0.42f);
                int heightDp = videoSize.height > videoSize.width
                        ? Math.min(460, maxHeightDp)
                        : Math.min(250, maxHeightDp);
                ViewGroup.LayoutParams params = videoFrame.getLayoutParams();
                params.height = Math.round(heightDp * metrics.density);
                videoFrame.setLayoutParams(params);
            }

            @Override
            public void onPlaybackStateChanged(int playbackState) {
                if (playbackState == Player.STATE_READY) {
                    posterView.setVisibility(View.GONE);
                    playOverlay.setVisibility(View.GONE);
                }
            }
        });
        player.setMediaItem(MediaItem.fromUri(videoUrl));
        player.prepare();
        player.play();
    }

    @Override
    protected void onStop() {
        if (playerView != null) playerView.setPlayer(null);
        if (player != null) {
            player.release();
            player = null;
        }
        super.onStop();
    }
}
