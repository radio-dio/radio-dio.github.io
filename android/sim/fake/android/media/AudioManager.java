package android.media;
import java.util.*;
public class AudioManager{public static final String ACTION_AUDIO_BECOMING_NOISY="noisy";public static final int MODE_NORMAL=0,STREAM_MUSIC=3,AUDIOFOCUS_GAIN=1,AUDIOFOCUS_LOSS=-1,AUDIOFOCUS_LOSS_TRANSIENT=-2,AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK=-3,AUDIOFOCUS_REQUEST_GRANTED=1;
 public interface OnAudioFocusChangeListener{void onAudioFocusChange(int c);} public OnAudioFocusChangeListener l;public boolean other;public int mode;
 public int getMode(){return mode;}public boolean isMusicActive(){return other||MediaPlayer.any();}public int requestAudioFocus(OnAudioFocusChangeListener l,int a,int b){this.l=l;return 1;}public int abandonAudioFocus(OnAudioFocusChangeListener l){this.l=null;return 1;}public int getStreamVolume(int s){return 7;}public int getStreamMaxVolume(int s){return 15;}}
