// Copyright Jonathan Jackson. Creates signed offline threat snapshots from a domain-list file.
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import com.ibm.icu.text.IDNA;
import java.security.*;
import java.util.*;

public final class ThreatPack {
    public static void main(String[] args) throws Exception {
        if(args.length!=6) throw new IllegalArgumentException("Usage: ThreatPack <domains.txt> <YYYY-MM-DD> <source name> <keystore.jks> <output.tqdb> <revision>");
        long revision=Long.parseLong(args[5]);if(revision<1)throw new IllegalArgumentException("Revision must be positive");java.time.LocalDate.parse(args[1]);if(args[2].isBlank()||args[2].length()>160)throw new IllegalArgumentException("Source name must contain 1–160 characters");
        char[] sp=Objects.requireNonNull(System.getenv("TORUS_STORE_PASSWORD"),"Set TORUS_STORE_PASSWORD").toCharArray();
        char[] kp=Objects.requireNonNull(System.getenv("TORUS_KEY_PASSWORD"),"Set TORUS_KEY_PASSWORD").toCharArray();
        var ks=KeyStore.getInstance("JKS");try(var in=Files.newInputStream(Path.of(args[3]))){ks.load(in,sp);}
        SortedSet<byte[]> hashes=new TreeSet<>(Arrays::compareUnsigned);var md=MessageDigest.getInstance("SHA-256");var idna=IDNA.getUTS46Instance(IDNA.USE_STD3_RULES|IDNA.NONTRANSITIONAL_TO_ASCII|IDNA.CHECK_BIDI|IDNA.CHECK_CONTEXTJ);
        try(var stream=Files.lines(Path.of(args[0]))) {stream.forEach(line->{try{
            var info=new IDNA.Info();var dest=new StringBuilder();idna.nameToASCII(line.strip().replaceAll("\\.+$",""),dest,info);if(info.hasErrors())return;String s=dest.toString().toLowerCase(Locale.ROOT);
            if(s.indexOf('.')>0 && s.length()<=253) hashes.add(Arrays.copyOf(md.digest(s.getBytes(StandardCharsets.UTF_8)),16));
        }catch(IllegalArgumentException ignored){}});}
        if(hashes.isEmpty()||hashes.size()>2_000_000) throw new IllegalArgumentException("Invalid domain count");
        var payload=new ByteArrayOutputStream();try(var d=new DataOutputStream(payload)) {d.writeUTF("TQDB2");d.writeUTF(args[1]);d.writeUTF(args[2]);d.writeLong(revision);d.writeInt(hashes.size());for(byte[] h:hashes)d.write(h);}
        var sig=Signature.getInstance("SHA256withRSA");sig.initSign((PrivateKey)ks.getKey("torusqrpro",kp));sig.update(payload.toByteArray());byte[] signature=sig.sign();
        try(var out=new DataOutputStream(Files.newOutputStream(Path.of(args[4])))){out.writeInt(payload.size());payload.writeTo(out);out.writeInt(signature.length);out.write(signature);}
        Arrays.fill(sp,'\0');Arrays.fill(kp,'\0');System.out.println("Signed domains: "+hashes.size());
    }
}
