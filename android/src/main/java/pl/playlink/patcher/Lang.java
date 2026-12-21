package pl.playlink.patcher;

final class Lang {
    static volatile boolean polish;
    static String t(String english,String polishText) {
        return polish ? polishText : english;
    }
}
