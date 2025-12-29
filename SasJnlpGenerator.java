import java.io.*;
import java.util.zip.*;
import java.util.*;

public class SasJnlpGenerator {
    private static final long LICENSE_DURATION = 86400000L; // 24 Hours
    private static final long MAX_CLOCK_DIFF = 3600000L; // 1 Hour
    private static final String CLASS_NAME = "com.eoos.gm.tis2web.sas.common.system.LCI";

    public static void main(String[] args) {
        try {
            // Updated paths for your workspace
            String templatePath = "JNLP FILE/download (20).jnlp";
            String outputPath = "launch_sas_standalone.jnlp";

            File tplFile = new File(templatePath);
            if (!tplFile.exists()) {
                System.err.println("Error: Template " + tplFile.getAbsolutePath() + " not found.");
                return;
            }

            System.out.println("[*] Generating fresh LCI blob...");
            byte[] compressedBlob = generateLciBlob();
            String base64Blob = base64Encode(compressedBlob);

            System.out.println("[*] Updating JNLP template...");
            String content = readFile(tplFile);

            // Replaces the lci value property
            // We use a regex that handles the structure precisely
            String searchPattern = "name=\"lci\" value=\"[^\"]*\"";
            String replacement = "name=\"lci\" value=\"" + base64Blob + "\"";
            content = content.replaceFirst(searchPattern, replacement);

            writeFile(new File(outputPath), content);

            System.out.println("[*] Success! JNLP generated: " + outputPath);
            System.out.println("[*] Valid until: " + new Date(System.currentTimeMillis() + LICENSE_DURATION));
            System.out.println("\nTo launch, run:\njavaws \"" + outputPath + "\"");

        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private static byte[] generateLciBlob() throws IOException {
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        DataOutputStream dos = new DataOutputStream(bos);

        // Java Serialization Header (Magic: AC ED, Version: 00 05)
        dos.write(new byte[] { (byte) 0xac, (byte) 0xed, 0x00, 0x05 });
        // TC_OBJECT (0x73), TC_CLASSDESC (0x72)
        dos.write(new byte[] { 0x73, 0x72 });

        // Class Name
        dos.writeShort(CLASS_NAME.length());
        dos.writeBytes(CLASS_NAME);

        // SerialVersionUID (1), Metadata Flags (0x02 = Serializable), Field Count (3)
        dos.writeLong(1L);
        dos.writeByte(0x02);
        dos.writeShort(3);

        // Fields: licenseDuration (J), maxClockDiff (J), serverTimestamp (J)
        writeField(dos, "licenseDuration", 'J');
        writeField(dos, "maxClockDiff", 'J');
        writeField(dos, "serverTimestamp", 'J');

        // End of Class Description (TC_ENDBLOCKDATA 0x78, TC_NULL 0x70)
        dos.write(new byte[] { 0x78, 0x70 });

        // Field Values (All Longs)
        dos.writeLong(LICENSE_DURATION);
        dos.writeLong(MAX_CLOCK_DIFF);
        dos.writeLong(System.currentTimeMillis());

        byte[] rawData = bos.toByteArray();

        // Compress using Deflater (zlib)
        ByteArrayOutputStream compressed = new ByteArrayOutputStream();
        Deflater deflater = new Deflater();
        deflater.setInput(rawData);
        deflater.finish();
        byte[] buffer = new byte[1024];
        while (!deflater.finished()) {
            int count = deflater.deflate(buffer);
            compressed.write(buffer, 0, count);
        }
        return compressed.toByteArray();
    }

    private static void writeField(DataOutputStream dos, String name, char type) throws IOException {
        dos.writeByte((byte) type);
        dos.writeShort(name.length());
        dos.writeBytes(name);
    }

    private static String base64Encode(byte[] d) {
        String b = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/";
        StringBuilder r = new StringBuilder();
        for (int i = 0; i < d.length; i += 3) {
            int v = (d[i] & 0xFF) << 16;
            if (i + 1 < d.length)
                v |= (d[i + 1] & 0xFF) << 8;
            if (i + 2 < d.length)
                v |= (d[i + 2] & 0xFF);
            r.append(b.charAt((v >> 18) & 0x3F));
            r.append(b.charAt((v >> 12) & 0x3F));
            r.append(i + 1 < d.length ? b.charAt((v >> 6) & 0x3F) : '=');
            r.append(i + 2 < d.length ? b.charAt(v & 0x3F) : '=');
        }
        return r.toString();
    }

    private static String readFile(File file) throws IOException {
        InputStream is = new FileInputStream(file);
        byte[] buffer = new byte[(int) file.length()];
        is.read(buffer);
        is.close();
        return new String(buffer, "UTF-8");
    }

    private static void writeFile(File file, String content) throws IOException {
        OutputStream os = new FileOutputStream(file);
        os.write(content.getBytes("UTF-8"));
        os.close();
    }
}
