// Copyright Jonathan Jackson. Compiles public suffix matching rules to a compact lookup asset.
import java.io.*;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import com.ibm.icu.text.IDNA;
import java.security.MessageDigest;
import java.util.*;

public final class SuffixPack {
    public static void main(String[] args) throws Exception {
        if(args.length!=2)throw new IllegalArgumentException("Usage: SuffixPack <public_suffix_list.dat> <output.tqps>");
        List<SortedSet<byte[]>> groups=List.of(new TreeSet<>(Arrays::compareUnsigned),new TreeSet<>(Arrays::compareUnsigned),new TreeSet<>(Arrays::compareUnsigned));
        MessageDigest md=MessageDigest.getInstance("SHA-256");var idna=IDNA.getUTS46Instance(IDNA.USE_STD3_RULES|IDNA.NONTRANSITIONAL_TO_ASCII|IDNA.CHECK_BIDI|IDNA.CHECK_CONTEXTJ);
        try(var stream=Files.lines(Path.of(args[0]))) {stream.forEach(line->{String s=line.strip();if(s.isEmpty()||s.startsWith("//"))return;int group=0;if(s.startsWith("*.")){group=1;s=s.substring(2);}else if(s.startsWith("!")){group=2;s=s.substring(1);}var info=new IDNA.Info();var dest=new StringBuilder();idna.nameToASCII(s,dest,info);if(info.hasErrors())throw new IllegalArgumentException("Invalid suffix rule");s=dest.toString().toLowerCase(Locale.ROOT);groups.get(group).add(Arrays.copyOf(md.digest(s.getBytes(StandardCharsets.UTF_8)),16));});}
        try(var out=new DataOutputStream(Files.newOutputStream(Path.of(args[1])))){out.writeUTF("TQPS1");for(var g:groups){out.writeInt(g.size());for(byte[] h:g)out.write(h);}}
        System.out.println("Compiled suffix rules: "+groups.stream().mapToInt(Set::size).sum());
    }
}
