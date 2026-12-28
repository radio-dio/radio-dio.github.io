package kr.radiodio.app;

/** 폰에 있는 곡 하나. bpm 0 = 아직 안 잼, -1 = 잴 수 없는 파일 */
final class Song {
    long id, size;
    String path = "", title = "", artist = "";
    int bpm;
    /** 분위기. null = 아직 안 물음, 빈 목록 = 모르는 곡 */
    java.util.List<String> mood;
    char inst = '?';
    /** 시대, 언어, 계절, 시간대. null = 아직 안 물음 */
    Facts facts;
    /** 크롬 라디오가 마지막으로 튼 때(Merge가 채운다) */
    long heard;
    double sec, rms = -21, density;
}
