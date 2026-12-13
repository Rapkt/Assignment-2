import java.nio.file.*;
import java.io.*;
import java.util.Arrays;
import java.util.HashMap;
import java.util.PriorityQueue;
import java.util.Comparator;
import java.util.Map;

public class Huffman{

    static class Bytechunks{
        final byte[] bytes;
        private final int hash;

        Bytechunks(byte[] bytes) {
            this.bytes = bytes;
            this.hash = Arrays.hashCode(bytes);
        }
        @Override
        public boolean equals(Object o){
            if(this == o) return true;
            if(!(o instanceof Bytechunks)) return false;
            Bytechunks other = (Bytechunks) o;
           return Arrays.equals(this.bytes,other.bytes);
        }
        @Override
        public int hashCode(){
            return this.hash;
        }
    }

    static class HuffmanNode{
        Bytechunks chunk;
        long freq;
        HuffmanNode left;
        HuffmanNode right;

        public HuffmanNode(Bytechunks chunk, long freq, HuffmanNode left, HuffmanNode right) {
            this.chunk = chunk;
            this.freq = freq;
            this.right = right;
            this.left = left;
        }
        public boolean isleaf(){
            return left == null && right == null;
        }
    }

    static class  BitOutputStream implements AutoCloseable{
        private final OutputStream out;
        private int currentByte = 0;
        private int bitCount = 0;

        BitOutputStream(Path out) throws IOException{
            this.out = new BufferedOutputStream(Files.newOutputStream(out),64*1024);
        }
        public void writeBit(int bit) throws IOException{
            currentByte = (currentByte << 1) | (bit & 1);
            bitCount++;
            if(bitCount == 8){
                out.write(currentByte);
                currentByte=0;
                bitCount=0;
            }
        }
        public void writeBits(String code) throws IOException{
            for(int i =0 ; i<code.length();i++){
                writeBit(code.charAt(i) == '1' ? 1:0);
            }
        }
        public void writeByte(byte b) throws IOException{
            if(bitCount == 0){
                out.write(b & 0xFF);
                return;
            }
            for(int i=7;i>=0;i--){
                writeBit((b >> i) & 1);
            }
        }

        public void writeInt(int v) throws IOException{
            for(int i=24;i>=0;i-=8){
                writeByte((byte)(v >>> i));
            }
        }

        public void writeLong(long v) throws IOException{
            for(int i=56;i>=0;i-=8){
                writeByte((byte)(v >>> i));
            }
        }
        @Override
        public void close() throws IOException {
            if(bitCount > 0){
                currentByte <<= (8 - bitCount);
                out.write(currentByte);
                currentByte=0;
                bitCount=0;
            }
            out.flush();
            out.close();
        }
    }

    static class BitInputStream implements AutoCloseable{
        private final BufferedInputStream In;
        private int currentByte = 0;
        private int bitsRemaning = 0;


        BitInputStream(Path out) throws IOException{
            this.In = new BufferedInputStream(Files.newInputStream(out),64*1024);
        }
        public int readBit() throws IOException{
            if(bitsRemaning == 0){
                currentByte = In.read();
                if(currentByte == -1){
                    throw new EOFException("Unexprected enf of compressed file");
                }
                bitsRemaning = 8;
            }
            bitsRemaning--;
            return (currentByte >>> bitsRemaning) & 1;
        }

        public byte readByte() throws IOException{
            if(bitsRemaning == 0){
                int b = In.read();
                if ( b== -1) throw new EOFException("unexprected end of compressed file");
                return (byte) b;
            }
            int result =0;
            for(int i=0;i<8;i++){
                result = (result << 1) | readBit();
            }
            return (byte) result;
        }

        public int readInt() throws IOException{
            int v = 0;
            for (int i = 0; i < 4; i++) {
                v = (v << 8) | (readByte() & 0xFF);
            }
            return v;
        }

        public long readLong() throws IOException{
            long v = 0;
            for (int i = 0; i < 8; i++) {
                v = (v << 8) | (readByte() & 0xFFL);
            }
            return v;
        }
        @Override
        public void close() throws IOException {
            In.close();
        }
    }


    private static HuffmanNode buildTree(Map<Bytechunks,Long> chunks){
        if(chunks.isEmpty()) return null;
        PriorityQueue<HuffmanNode> pqueue = new PriorityQueue<>(Comparator.comparingLong(node-> node.freq));
        for( Map.Entry<Bytechunks,Long>entry : chunks.entrySet()){
            pqueue.add(new HuffmanNode(entry.getKey(), entry.getValue(), null,null));
        }
        while(pqueue.size() >1){
            HuffmanNode left = pqueue.poll();
            HuffmanNode right = pqueue.poll();
            HuffmanNode merge = new HuffmanNode(null,left.freq+ right.freq,left,right);
            pqueue.add(merge);
        }
        return pqueue.poll();
    }


    private static void buildCodes(HuffmanNode node , String code , Map<Bytechunks,String> codes){
       if(node == null) return;
       if(node.isleaf()) {
           codes.put(node.chunk,code.isEmpty()? "0": code);
           return;
       }
       buildCodes(node.left,code+"0",codes);
       buildCodes(node.right,code+"1",codes);
    }


    private static void writeTree(HuffmanNode node , BitOutputStream bitOut) throws IOException{

        if(node.isleaf()){
            bitOut.writeBit(1);
            for(byte b : node.chunk.bytes){
                bitOut.writeByte(b);
            }
        }
        else{
            bitOut.writeBit(0);
            writeTree(node.left,bitOut);
            writeTree(node.right,bitOut);
        }
    }


    public static void compress(Path inputPath,Path outputPath,int n) throws IOException{
        HashMap<Bytechunks,Long> Chunks = new HashMap<>();
        byte[] leftover = new byte[0];
        long totalChunks = 0;
        try(BufferedInputStream in = new BufferedInputStream(Files.newInputStream(inputPath),64 * 1024)){
            byte[] buffer = new byte[n];
            int bytesRead;
            while((bytesRead = in.readNBytes(buffer,0,n)) > 0){
                if(bytesRead == n){
                    totalChunks++;
                    Bytechunks chunk =  new Bytechunks(Arrays.copyOf(buffer,n));
                    Chunks.merge(chunk,1L,Long::sum);
                }
                else{
                    leftover = Arrays.copyOf(buffer,bytesRead);
                    break;
                }
            }
        }
        HuffmanNode root = buildTree(Chunks);
        Map<Bytechunks,String> codes = new HashMap<>();
        if(root != null){
            buildCodes(root,"",codes);
        }
        try(BitOutputStream bitOut = new BitOutputStream(outputPath)){
            bitOut.writeInt(n);
            bitOut.writeLong(totalChunks);
            bitOut.writeInt(leftover.length);
            for( byte b : leftover){
                bitOut.writeByte(b);
            }

            if(root != null){
                writeTree(root,bitOut);
            }
            if(totalChunks > 0){
                try(BufferedInputStream in = new BufferedInputStream(Files.newInputStream(inputPath),64 * 1024)){
                    byte[] buffer = new byte[n];
                    while(in.readNBytes(buffer,0,n) == n){
                        String code = codes.get(new Bytechunks(buffer));
                        bitOut.writeBits(code);
                    }
                }
            }
        }
    }

    private static HuffmanNode readTree(int n , BitInputStream bitIn) throws IOException{

        if(bitIn.readBit() == 1){
            byte[] bytes = new byte[n];
            for(int i=0;i<n;i++){
                bytes[i] = bitIn.readByte();
            }
            return new HuffmanNode(new Bytechunks(bytes),0,null,null);
        }
        else{
            HuffmanNode left = readTree(n,bitIn);
            HuffmanNode right = readTree(n,bitIn);
            return new  HuffmanNode(null , 0 , left , right );
        }
    }
    public static void deCompress(Path inputPath , Path outputPath) throws IOException{
        try(BufferedOutputStream out = new BufferedOutputStream(Files.newOutputStream(outputPath),64 * 1024);
            BitInputStream bitIn = new BitInputStream(inputPath);
        ){
            int n = bitIn.readInt();
            long totalChunks = bitIn.readLong();
            int leftoverLen = bitIn.readInt();

            byte[] leftover = new byte[leftoverLen];
            for(long i=0;i<leftoverLen;i++){
                leftover[Math.toIntExact(i)] = bitIn.readByte();
            }
            if(totalChunks > 0){
                HuffmanNode root = readTree(n,bitIn);
                if(root.isleaf()){
                    for(int i=0;i<totalChunks;i++){
                        bitIn.readBit();
                        out.write(root.chunk.bytes);
                    }
                }
                else{
                    for(long i=0;i<totalChunks;i++){
                        HuffmanNode curr = root;
                        while(!curr.isleaf()){
                            curr = (bitIn.readBit() == 0) ? curr.left : curr.right;
                        }
                        out.write(curr.chunk.bytes);
                    }
                }
            }
            if( leftoverLen > 0){
                out.write(leftover);
            }
        }
    }

    public static void main(String[] args) throws IOException{
        if(args.length < 2){
            throw new IllegalArgumentException("missing arguments");
        }
        Path inputPath = Paths.get(args[1]);
        String fileName = inputPath.getFileName().toString();
        Path parent = inputPath.getParent();
        // compress
        if(args[0].equals("c")){
            if(args.length < 3) throw  new IllegalArgumentException("missing arguments");

            int n = Integer.parseInt(args[2]);
            if(n <=0){
                throw new IllegalArgumentException("byte value is wrong n: " + n);
            }
            String outName = "23011929." + n + "." + fileName + ".hc";
            Path output;
            if(parent != null){
                output = parent.resolve(outName);
            }
            else{
                output = Paths.get(outName);
            }
            long start = System.nanoTime();
            compress(inputPath,output,n);
            long end = System.nanoTime();
            System.out.println("time took");
            System.out.println((end - start)/1_000_000_000.0);
            if(Files.size(inputPath) == 0){
                System.out.println("empty input file");
            }
            else {
                double ratio = (double) Files.size(output) / Files.size(inputPath);
                System.out.println("the ratio is : "+ ratio);
            }
        }
        // decompress
        else if(args[0].equals("d")){
            if(fileName.endsWith(".hc")){
                fileName = fileName.substring(0,fileName.length()-3);
            }
            fileName = "extracted." + fileName;
            Path output;
            if(parent != null){
                output = parent.resolve(fileName);
            }
            else{
                output = Paths.get(fileName);
            }
            long start = System.nanoTime();
            deCompress(inputPath,output);
            long end = System.nanoTime();
            System.out.println("time took");
            System.out.println((end - start)/1_000_000_000.0);
        }
    }

}

