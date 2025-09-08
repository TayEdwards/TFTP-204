import java.io.IOException;
import java.net.*;

class TftpServer {

    private static final int TFTPPORT = 4861;
    private static final int BUFFER = 512;

    public void start_server() {

        try {

            DatagramSocket serverSocket = new DatagramSocket(TFTPPORT);

            System.out.println("TftpServer server starting on port " + TFTPPORT);

            //for (;;) {
                byte[] buff = new byte[BUFFER];
                //get our recieved packet
                DatagramPacket rPacket = new DatagramPacket(buff, buff.length);

                serverSocket.receive(rPacket);

                TftpServerWorker worker = new TftpServerWorker(rPacket, serverSocket);

                worker.start();
            //}

            
        } catch (IOException e) {
            System.err.println("Exception: " + e);
        }
    }

    public static void main(String args[]) {
        TftpServer d = new TftpServer();
        d.start_server();
    }
}