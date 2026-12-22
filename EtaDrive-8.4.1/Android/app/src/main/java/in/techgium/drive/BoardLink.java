package in.techgium.drive;

import java.util.UUID;

/** Selection is separate from the authenticated stop handshake. */
final class BoardLink {
    static final UUID SERVICE = UUID.fromString(Board.SERVICE);
    // The first packet we act on must be a current status with this board's flag.
    static boolean matches(byte[] frame) {
        return frame != null && frame.length==20 && frame[0]==0x22 &&
            ((frame[1]&0x20)!=0)==Board.WROOM;
    }
    // App-defined UUIDv8 namespace, leaving 90 random bits per session.
    // This keeps each app's history separate with the existing UUID column.
    static String sessionId() {
        String id=UUID.randomUUID().toString();
        return Board.TAG+id.substring(8,14)+"8"+id.substring(15);
    }
    static String historyFilter() {
        return "&session_id=gte."+Board.TAG+"-0000-0000-0000-000000000000"+
               "&session_id=lte."+Board.TAG+"-ffff-ffff-ffff-ffffffffffff";
    }
    private BoardLink() {}
}
