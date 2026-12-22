package in.techgium.drive;

final class Board {
    static final String LABEL="EtaDrive ESP32", MODEL="ESP32-WROOM";
    static final boolean WROOM=true;
    static final String SERVICE="0c2ab200-e543-4b54-9429-89d380fe6411";
    static final String TAG="ed320007";
    static final int BG=0xff121212, CARD=0xff22211f, TILE=0xff302e29, LINE=0xff494439;
    static final int ACCENT=0xffffbf55, SECONDARY=0xffffdf99, DARK=0xff291908, MUTE=0xffc7bfaf;
    static final int TX=17, ENCODER=5, SDA=21, SCL=22, STOP=19, BUZZER=18;
    private Board() {}
}
