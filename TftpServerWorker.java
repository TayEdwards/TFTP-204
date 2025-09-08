import java.io.*;
import java.net.*;
import java.util.Arrays;

public class TftpServerWorker extends Thread {
    private final DatagramPacket req;
    private final DatagramSocket serverSocket;
    public static final int BUFSIZE = 512;
    private static final byte RRQ = 1;
    private static final byte DATA = 2;
    private static final byte ACK = 3;
    private static final byte ERROR = 4;

    // constructor.
    public TftpServerWorker(DatagramPacket req, DatagramSocket serverSocket) {
        this.req = req;
        this.serverSocket = serverSocket;
    }

    private void sendfile(DatagramSocket serverSocket, byte[] dataPacket, InetAddress clientsAddress, int clientPortNum)
            throws IOException {
        /*
         * open the file using a FileInputStream and send it, one block at
         * a time, to the receiver.
         */
        String fileName = new String(dataPacket, 2, dataPacket.length - 4).trim();
        //String rootDir = "/home/te52/compx204/assignment3/files"; //#todo  
        File file = new File("files" + "/" + fileName);
        if (file.exists()) {
            // Try create our fileInputStream
            try (FileInputStream fis = new FileInputStream(file.getPath())) {
                byte[] buff = new byte[BUFSIZE];
                int bytesRead;
                short blkNum = 1;

                // read the file and catch the end of it
                while ((bytesRead = fis.read(buff)) != -1) {

                    byte[] datapkt = createDataPacket(blkNum, Arrays.copyOf(buff, bytesRead));

                    boolean ackRecieved = false;
                    int retransmit = 0;

                    //while we have a recieved ack and our re tranmit is less than 5 we send file
                    while (!ackRecieved && retransmit < 5) {
                        // the pack to send to the client
                        DatagramPacket sendPacket = new DatagramPacket(datapkt, datapkt.length, clientsAddress,
                                clientPortNum);
                        serverSocket.send(sendPacket); // send it!

                        ackRecieved = receiveAck(serverSocket, clientsAddress, clientPortNum, blkNum);

                        retransmit++;
                    }
                    //if we didnt get a ack
                    if(!ackRecieved){
                        System.out.println("Didnt recieve an acknowledgement after 5 retranmits");
                        return;
                    }

                    blkNum++; // increase our block number count

                }

            } catch (IOException e) {
                // print our error
                System.out.println(e);
                // send our error packet with the IOExcpetion
                createErrorPacket(serverSocket, clientsAddress, clientPortNum, e.getMessage());
            }

        }
        if (!file.exists()) {
            // send back ERROR BECAUSE THE FILE DOESNT EXIST
            String errorMessage = "File not found";
            System.out.println(errorMessage + "sending error packet.");

            createErrorPacket(serverSocket, clientsAddress, clientPortNum, errorMessage);
        } else {
            createErrorPacket(serverSocket, clientsAddress, clientPortNum, "Error in reading file");
        }
    }

    /**
     * override our run method gets our op code and calls the send file as well as the clients details
     */
    @Override
    public void run() {
        /*
         * parse the request packet, ensuring that it is a RRQ
         * and then call sendfile
         */
        try {

            InetAddress clientAddress = req.getAddress();
            int clientPortNum = req.getPort();
            byte[] packetData = req.getData();

            byte opcode = packetData[1];

            if (opcode == RRQ) {
                sendfile(serverSocket, packetData, clientAddress, clientPortNum);
            } else {
                System.out.println("Was not a read request from server");
            }

        } catch (IOException e) {
            System.out.println(e);
        }
    }

    /**
     * Send the first Ack to the server starting the block number at 0
     * 
     * @param serverSocket   the servers socket we are sending from
     * @param clientsAddress the clients ip address to send the datagram
     * @param clientPortNum  the port number to send to the datagram
     * @throws IOException
     */
    public static void firstAck(DatagramSocket serverSocket, InetAddress clientsAddress, int clientPortNum)
            throws IOException {
        // first acknowledgement packet
        byte[] ackPacket = createAckPacket((short) 0);
        // send the acknowledgement packet
        DatagramPacket sendPacket = new DatagramPacket(ackPacket, ackPacket.length, clientsAddress, clientPortNum);
        serverSocket.send(sendPacket);
    }

    /**
     * create our data packet to send
     * 
     * @param blkNum   the block number of the packet
     * @param fileData the file data to be sent
     * @return the data packet of the file to be sent.
     */
    public static byte[] createDataPacket(short blkNum, byte[] fileData) {
        // create the data packet with the op_code and file length.
        byte[] dataPacket = new byte[4 + fileData.length];

        // format our packet
        dataPacket[0] = 0;
        dataPacket[1] = DATA;
        dataPacket[2] = (byte) (blkNum >> 8); //store the higher 8 bits of blknum
        dataPacket[3] = (byte) (blkNum & 0xFF); // masks the rest of the packet

        // copy the formatted packet so we can return the data packet to be sent
        System.arraycopy(fileData, 0, dataPacket, 4, fileData.length);

        return dataPacket;
    }

    /**
     * Format our Acknowledge Pack with our block number
     * 
     * @param blkNum our block number
     * @return returns a byte array formated for acknowledgement packet
     */
    public static byte[] createAckPacket(short blkNum) {
        // create the size of our pack 32 bits
        byte[] ackPacket = new byte[4];
        // first byte is 0
        ackPacket[0] = 0;
        // 2nd byte is three for our acknowledge
        ackPacket[1] = ACK;
        // ensure our block number is transmited  across the two bytes
        ackPacket[2] = (byte) (blkNum >> 8); // store the higher 8 bits of blknum
        ackPacket[3] = (byte) (blkNum & 0xFF); // store the lower 8 bits  of blknum

        return ackPacket;
    }

    /**
     * Create our error packet and sned it to the client
     * 
     * @param serverSocket  the socket we are sending from
     * @param clientAddress the client address we are sending to
     * @param clientPort    the clients porNum
     * @param errorMessage  the message top be sent
     * @return
     * @throws IOException
     */
    public static byte[] createErrorPacket(DatagramSocket serverSocket, InetAddress clientAddress, int clientPort,
            String errorMessage) throws IOException {
        byte[] errPacket = new byte[4 + errorMessage.length() + 1]; // plus 1 for null terminator
        byte[] errMessage = errorMessage.getBytes();

        errPacket[0] = 0;
        errPacket[1] = ERROR;
        errPacket[2] = 0;
        errPacket[3] = ERROR;

        System.arraycopy(errMessage, 0, errPacket, 4, errMessage.length);
        errPacket[errPacket.length - 1] = 0;
        DatagramPacket sendPacket = new DatagramPacket(errPacket, errPacket.length, clientAddress, clientPort);
                
        System.out.println("We have created error packet for client now sending..");

        serverSocket.send(sendPacket);

        return errPacket;
    }

    /**
     * Handles our recived acknowledgement if our opcode is incorrect we print it
     * out
     * 
     * @param serverSocket  our server socket we are reciving and sneding data on
     * @param clinetAddress client address the recived packet is from
     * @param clientPortNum our clients portNum
     * @param blkNum        the block number we are expecting to recive
     * @throws IOException
     */
    public static boolean receiveAck(DatagramSocket serverSocket, InetAddress clinetAddress, int clientPortNum,
            short blkNum) throws IOException {

        serverSocket.setSoTimeout(5000);

        byte[] ackBuffer = new byte[4];
        DatagramPacket recievedPacket = new DatagramPacket(ackBuffer, ackBuffer.length);

        try {
            // get the ackPacket recived
            serverSocket.receive(recievedPacket);

            // check our opcode is ack should be 3 if not preint out the ackPacket;
            if (recievedPacket.getData()[1] != ACK) {
                System.out.println("Incorrect opcode: " + recievedPacket.getData()[1]);
                return false;
            }
            // get the block number that has been recieved from the packet
            short blkNumRecieved = (short) (((recievedPacket.getData()[2] & 0xFF) << 8)
                    | (recievedPacket.getData()[3] & 0xFF));
            // if the recived block number is not the block number we are expecting we need
            // to print it out to see.
            if (blkNumRecieved != blkNum) {
                System.out.println("Block number recieved wasn't correct recevied: " + blkNumRecieved
                        + " but it should have been " + blkNum);
                        return false;

            }
            //we have recieved our block number
            System.out.println("Server received ACK for block number " + blkNum);
            return true;

        } catch (SocketTimeoutException e) {
            System.out.println("Time out expection didnt recieve the Ack for the block number " + blkNum);
            // we should probably add retranmission
            return false;
        }

    }

}