package android.media.session;
import java.util.*;
public class PlaybackState{public static final long ACTION_PLAY=1,ACTION_PAUSE=2,ACTION_PLAY_PAUSE=4,ACTION_SKIP_TO_NEXT=8,ACTION_SKIP_TO_PREVIOUS=16,PLAYBACK_POSITION_UNKNOWN=-1;public static final int STATE_PLAYING=3,STATE_BUFFERING=6,STATE_PAUSED=2;public static class Builder{public Builder setActions(long a){return this;}public Builder setState(int a,long b,float c){return this;}public PlaybackState build(){return null;}}}
