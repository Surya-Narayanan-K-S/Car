package in.techgium.drive;

final class Board {
    static final String LABEL="EtaDrive S3", MODEL="ESP32-S3";
    static final boolean WROOM=false;
    static final String SERVICE="0c2ab300-e543-4b54-9429-89d380fe6411";
    static final String TAG="ed330007";
    static final int BG=0xff081321, CARD=0xff112434, TILE=0xff19334a, LINE=0xff2a475e;
    static final int ACCENT=0xff4fe3ed, SECONDARY=0xff9ebeff, DARK=0xff061f27, MUTE=0xffa6bdd2;
    static final int TX=18, ENCODER=12, SDA=8, SCL=9, STOP=7, BUZZER=6;
    private Board() {}
}
