package kg.radio.mobile;
import android.app.PendingIntent;
import android.content.Intent;
import android.os.*;
import androidx.annotation.Nullable;
import androidx.media3.common.*;
import androidx.media3.common.util.UnstableApi;
import androidx.media3.datasource.DefaultHttpDataSource;
import androidx.media3.exoplayer.*;
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory;
import androidx.media3.session.*;
import java.util.ArrayList;
@UnstableApi
public class RadioService extends MediaSessionService {
 private ExoPlayer player; private MediaSession session; private final Handler handler=new Handler(Looper.getMainLooper());
 private String activeId=""; private int retries=0; private boolean switching=false;
 private final Runnable timeout=()->{if(player!=null&&player.getPlayWhenReady()&&player.getPlaybackState()==Player.STATE_BUFFERING)retry();};
 private void watch(){handler.removeCallbacks(timeout);if(player!=null&&player.getPlayWhenReady()&&player.getPlaybackState()==Player.STATE_BUFFERING)handler.postDelayed(timeout,12000);}
 @Override public void onCreate(){super.onCreate();
  DefaultHttpDataSource.Factory http=new DefaultHttpDataSource.Factory().setUserAgent("KG Radio/4.0").setConnectTimeoutMs(6500).setReadTimeoutMs(8500).setAllowCrossProtocolRedirects(true);
  player=new ExoPlayer.Builder(this).setMediaSourceFactory(new DefaultMediaSourceFactory(http)).setLoadControl(new DefaultLoadControl.Builder().setBufferDurationsMs(12000,35000,1500,3000).build()).build();
  player.setAudioAttributes(new AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MUSIC).build(),true);
  player.setHandleAudioBecomingNoisy(true);player.setWakeMode(C.WAKE_MODE_NETWORK);
  player.addListener(new Player.Listener(){
   @Override public void onMediaItemTransition(@Nullable MediaItem item,int reason){String id=item==null?"":item.mediaId;if(!activeId.equals(id)){activeId=id;retries=0;}watch();}
   @Override public void onPlaybackStateChanged(int state){watch();if(state==Player.STATE_READY&&player.getPlayWhenReady()){MediaItem item=player.getCurrentMediaItem();if(item!=null&&item.localConfiguration!=null)getSharedPreferences("radio",0).edit().putString("good:"+item.mediaId,item.localConfiguration.uri.toString()).putString("last",item.mediaId).apply();}}
   @Override public void onPlayWhenReadyChanged(boolean value,int reason){watch();}
   @Override public void onPlayerError(PlaybackException e){handler.post(()->{if(player!=null&&player.getPlayWhenReady())retry();});}
  });
  PendingIntent pi=PendingIntent.getActivity(this,0,new Intent(this,MainActivity.class),PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
  session=new MediaSession.Builder(this,player).setSessionActivity(pi).build();
 }
 private void retry(){if(player==null||switching||!player.getPlayWhenReady())return;handler.removeCallbacks(timeout);MediaItem old=player.getCurrentMediaItem();if(old==null)return;
  Bundle b=old.mediaMetadata.extras;ArrayList<String> urls=b==null?null:b.getStringArrayList("urls");
  if(urls==null||urls.isEmpty()||retries>=Math.min(4,urls.size()+1)){player.pause();player.stop();return;}
  String previous=old.localConfiguration==null?"":old.localConfiguration.uri.toString();int i=urls.indexOf(previous);String next=urls.get((i+1)%urls.size());retries++;switching=true;
  player.setMediaItem(old.buildUpon().setUri(next).build());player.prepare();player.play();switching=false;watch();
 }
 @Nullable @Override public MediaSession onGetSession(MediaSession.ControllerInfo c){return session;}
 @Override public void onDestroy(){handler.removeCallbacksAndMessages(null);if(session!=null){session.release();session=null;}if(player!=null){player.release();player=null;}super.onDestroy();}
}