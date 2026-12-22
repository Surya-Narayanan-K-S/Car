package in.techgium.drive;

public final class SteeringTest {
    static byte[] primary(boolean back,int ack,char command) {
        byte[] b=ControlTest.info(8,ack,command);
        b[19]=(byte)(back?1:0);
        return b;
    }
    public static void main(String[] args) {
        SteeringGesture g=new SteeringGesture();
        assert !g.begin(1.2f,0);
        assert g.begin(0,0) && g.move(0,0)==0;
        assert g.move(.11f,0)==0 && g.move(.25f,0)=='R';
        assert g.move(.10f,0)=='R'; // hysteresis
        assert g.move(.01f,0)==0 && !g.active() && g.rotation()==0;
        assert g.move(-.77f,0)==0; // no second direction without new touch
        assert g.begin(0,0) && g.move(-.40f,0)=='L';
        assert g.move(.38f,0)==0 && !g.active();
        assert g.begin(0,-1) && g.move(.5f,-.866f)=='R';
        assert g.move(1,0)=='R' && g.rotation()==85;
        assert g.move(.01f,0)==0 && !g.active();
        assert g.begin(0,-1) && g.move(-.5f,-.866f)=='L';
        assert g.cancel()==0 && g.rotation()==0;
        assert g.begin(-.95f,.10f) && g.move(-.95f,-.35f)=='R'; // angle wrap
        assert g.move(1.6f,0)==0 && !g.active();
        assert g.begin(1,0) && g.move(-1,0)==0 && !g.active(); // jump
        System.out.println("PASS: hub and rim, dead zone, neutral, no flip, wrap, exits and cancel");

        DriveSession s=new DriveSession();
        assert s.returnLink(10)==DriveSession.ReturnLink.OFFLINE;
        s.accept(primary(false,0,'S'),100);
        assert s.poll(100)[0]=='S';s.completed();
        s.accept(primary(false,1,'S'),130);
        assert s.returnLink(131)==DriveSession.ReturnLink.ONE_WAY && !s.unoLive(131);
        assert s.ready(132) && g.begin(0,0);
        assert s.press(g.move(-.5f,0),145) && s.poll(145)[0]=='L';
        s.completed();s.accept(primary(false,2,'L'),165);
        assert s.lastDriveWheel==null && s.lastDrive.tx=='L';
        assert s.poll(265)[0]=='L';s.completed();
        g.cancel();s.stop();assert s.poll(270)[0]=='S';s.completed();
        assert !s.press('R',272);
        s.accept(primary(false,4,'S'),300);
        assert g.begin(0,0) && s.press(g.move(.59f,0),301) && s.poll(301)[0]=='R';
        s.completed();g.cancel();s.stop();assert s.poll(302)[0]=='S';s.completed();
        s.accept(primary(true,6,'S'),310);
        assert s.returnLink(312)==DriveSession.ReturnLink.WAITING;
        s.accept(ControlTest.range(11,'S'),320);
        assert s.returnLink(323)==DriveSession.ReturnLink.LIVE;
        s.accept(primary(false,6,'S'),330);
        assert s.returnLink(331)==DriveSession.ReturnLink.LOST && !s.unoLive(331);
        s.accept(ControlTest.range(9,'S'),340);
        s.accept(primary(true,6,'S'),350);
        assert s.returnLink(351)==DriveSession.ReturnLink.LIVE && !s.press('L',352);
        assert s.returnLink(851)==DriveSession.ReturnLink.OFFLINE;
        System.out.println("PASS: one-way steering, stop handshake, missing, live and lost returns, recovery into obstacle lock");
    }
}
