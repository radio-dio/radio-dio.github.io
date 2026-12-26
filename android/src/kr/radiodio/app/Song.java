package kr.radiodio.app;

/** 폰에 있는 곡 하나. bpm 0 = 아직 안 잼, -1 = 잴 수 없는 파일 */
final class Song {
    long id, size;
    String path = "", title = "", artist = "";
    int bpm;
    double sec, rms = -21, density;
}
