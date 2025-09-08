import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.net.SocketException;
import java.net.SocketTimeoutException;
import java.util.Scanner;

class TftpClient {

    private static final int TFTPPORT = 4861;
    // our packet size is 512 bytes
    public static final int BUFFER = 512;
    private static final byte RRQ = 1;
    private static final byte ACK = 3;
    private static final byte ERROR = 4;

    public static void main(String[] args) throws IOException {
        // so we can get the filename requested.
        Scanner scanner = new Scanner(System.in);
        // get our local host can always use scanner for this if we need it to be
        // dynamic
        InetAddress serverIp = InetAddress.getByName("localhost");

        // try create our socket.
        try (DatagramSocket clientSocket = new DatagramSocket()) {

            // set our timeout 5 seconds seems okay
            clientSocket.setSoTimeout(5000);

            // get our file name
            System.out.println("File name requested ");
            String fileName = scanner.nextLine();

            // send the readrequest for the filename
            sendRRQ(clientSocket, fileName, serverIp, TFTPPORT);

        } catch (SocketException e) {
            System.out.println(e);
        } finally {
            scanner.close();
        }

    }

    /**
     * sends the RRQ packet to the server
     * 
     * @param clientSocket  our client socket to send from
     * @param fileName      name of our file
     * @param serverAddress the servers ip address
     * @param serverPort    the servers port number
     * @throws IOException
     */
    public static void sendRRQ(DatagramSocket clientSocket, String fileName, InetAddress serverAddress, int serverPort)
            throws IOException {
        // get our file name
        fileName = new File(fileName).getName();

        // call the readRequest method to format the RRQ with the filename
        byte[] rrqPacket = readRequestPacket(fileName);

        // send the rrq packet to the server
        DatagramPacket sendPacket = new DatagramPacket(rrqPacket, rrqPacket.length, serverAddress, serverPort);

        // send it!
        clientSocket.send(sendPacket);

        // get the recived File
        unpackFile(clientSocket, fileName);
    }

    /**
     * format our readrequest packet
     * 
     * @param fileName the filename we are looking for
     * @return the packet formated for RRQ
     */
    private static byte[] readRequestPacket(String fileName) {
        // create the byte array for the fileName
        byte[] fileNameArray = fileName.getBytes();

        // get the byte size of our filename and add 4 for opcode
        byte[] rrqPacket = new byte[fileNameArray.length + 4];

        // set our op code first bytes 0,1
        rrqPacket[0] = 0;
        rrqPacket[1] = RRQ;

        // Copy the file name byte array into rrqPacket starting at index 2 (after the opcode).
        System.arraycopy(fileNameArray, 0, rrqPacket, 2, fileNameArray.length);

        // add null terminator to the end of the packet 
        rrqPacket[rrqPacket.length - 1] = 0;

        return rrqPacket;
    }

    /**
     * Format our Acknowledge Pack with our block number
     * 
     * @param blkNum our block number
     * @return returns a byte array formated for acknowledgement packet
     */
    public static byte[] createAckPacket(short blkNum) {
        // create the size of our pack
        byte[] ackPacket = new byte[4];
        // first byte is 0
        ackPacket[0] = 0;
        // 2nd byte is three for our acknowledge
        ackPacket[1] = ACK;
        // store the block number 16 bit into high bytes ackpacket[2] and low bytes into [3]
        ackPacket[2] = (byte) (blkNum >> 8);
        ackPacket[3] = (byte) (blkNum & 0xFF); // masks the rest of the packet

        return ackPacket;
    }

    /**
     * Send the Ack to the server starting the block number at 0
     * 
     * @param clientSocket  the clients socket we are sending from
     * @param serverAddress the servers address we are sending too
     * @param serverPortNum the port number to send to the datagram
     * @throws IOException
     */
    public static void sendAck(DatagramSocket clientSocket, InetAddress serverAddress, int serverPortNum, Short blkNum)
            throws IOException {
        // first acknowledgement packet starts at 0 which is our block number to start
        // so will have to increment it each time
        byte[] ackPacket = createAckPacket(blkNum);
        // create the acknowledgement packet
        DatagramPacket sendPacket = new DatagramPacket(ackPacket, ackPacket.length, serverAddress, serverPortNum);
        // send the packet.
        clientSocket.send(sendPacket);
    }

    /**
     * Unpack our datagram 
     * @param clientSocket
     * @param fileName
     * @throws IOException
     */
    public static void unpackFile(DatagramSocket clientSocket, String fileName) throws IOException {
        try (ByteArrayOutputStream bos = new ByteArrayOutputStream()) {
            //where to save our file
            //String rootDir = "/home/te52/compx204/assignment3/from";
            // block number will now be one because we have recieved the file so from the
            // server it will be 0
            short blkNum = 1;
            // way to keep us in the loop to receive the whole file.
            boolean check = false;
            // while check == false we need to keep getting the file packets till the file
            // is received.
            while (!check) {
                // create a buffer of 512 bytes for file and add 4 bytes for the header
                byte[] buf = new byte[BUFFER + 4];

                DatagramPacket filePacket = new DatagramPacket(buf, buf.length);
                
                //recieve packet
                //get op code
                //check the op code for error break 


                try {
                    // get the packet with the file from the client socket
                    clientSocket.receive(filePacket);

                    //cdebugging the op code for the break in unpackfile.
                    byte op_code = filePacket.getData()[1];
                    System.out.println("op code " + op_code);

                    //check to see if the opcode is a error  if so break out 
                    if(op_code == ERROR){
                        System.out.println("Error in packet we have recieved.");
                        break;
                    }
                    
                    // extract the block number first part of the array should be [0], [1] will be
                    // the type of packet and [2],[3] will be our block number
                    short blockNum = (short) (((filePacket.getData()[2] & 0xFF) << 8)
                            | (filePacket.getData())[3] & 0xFF);



                    //some error checking
                    System.out.println("Print out our block number " + blkNum + " server recieved block Number should be " + blockNum);

                    if (blkNum == blockNum) {
                        // create our buffer size with the packet length - 4 for opcode and terminator.
                        int bufferSize = filePacket.getLength() - 4;
                        //check if the file packet is a error but its not getting here! opcode is 4 and so is error code... #TODO FIX THIS ERROR PACKET NOT BREAKING LOOP.
                        if(op_code == ERROR){
                            System.out.println("Error recieved from the server for block number " + blkNum);
                            break;
                        }

                        // get our file start at byte 4 with our length of our filePacket
                        bos.write(filePacket.getData(), 4, bufferSize);

                        //send ack for each block of code
                        sendAck(clientSocket, filePacket.getAddress(), filePacket.getPort(), blockNum);

                        blkNum++; // increase our block number

                        System.out.println("file is in process current block number " + blkNum);

                        // check for last packet for the file
                        if (bufferSize < BUFFER) {
                            check = true;
                        }
                    }else{
                        //#TODO send back error packet to server that block number is incorrect
                        //incorrect block number recived
                        System.out.println("block number incorrect recived block number " + blockNum + " Expected block number " + blkNum);
                        //createErrorPacket();
                        createErrorPacket(clientSocket, filePacket.getAddress(), filePacket.getPort(), "Error in upackingfile method");
                    }


                } 
                catch (SocketTimeoutException e) {
                    System.out.println(e);
                    //MAYBE WE GET STUCK IN THIS SOCKET TIMEOUT BEFORE BREAK??
                }
            }
            //use our binary out put stream to write our file output stream
            try(FileOutputStream fos = new FileOutputStream("from" + "/" +  fileName)){
                fos.write(bos.toByteArray());
                System.out.println("File has been saved: " + fileName);
            }

        }
    }

        /**
     * Create our error packet and sned it to the client
     * 
     * @param clientSocket  the socket we are sending from
     * @param serverAddress the server address we are sending to
     * @param serverPort    the server porNum
     * @param errorMessage  the message top be sent
     * @return
     * @throws IOException
     */
    public static byte[] createErrorPacket(DatagramSocket clientSocket, InetAddress serverAddress, int serverPort,
            String errorMessage) throws IOException {
        byte[] errPacket = new byte[4 + errorMessage.length() + 1]; // plus 1 for null terminator
        byte[] errMessage = errorMessage.getBytes();
        
        //create error packet
        errPacket[0] = 0;
        errPacket[1] = ERROR;
        errPacket[2] = 0;
        errPacket[3] = ERROR;

        System.arraycopy(errMessage, 0, errPacket, 4, errMessage.length);
        errPacket[errPacket.length - 1] = 0;
        DatagramPacket sendPacket = new DatagramPacket(errPacket, errPacket.length, serverAddress, serverPort);
        
        //okay we are hitting this at the end of our file sent even tho its correct.
        System.out.println("We have created error packet for server now sending..");

        clientSocket.send(sendPacket);

        return errPacket;
    }

}
