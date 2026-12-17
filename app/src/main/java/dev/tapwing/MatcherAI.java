package dev.tapwing;

import ai.onnxruntime.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.util.*;
import java.util.regex.*;

/** Worker-thread only. MiniLM WordPiece, masked mean pooling and cosine ranking. */
final class MatcherAI implements AutoCloseable {
    private final Map<String,Integer> vocab=new HashMap<>();
    private final OrtEnvironment env=OrtEnvironment.getEnvironment();
    private final OrtSession session;
    MatcherAI(InputStream words, byte[] model) throws Exception {
        try(BufferedReader br=new BufferedReader(new InputStreamReader(words, StandardCharsets.UTF_8))) {
            int i=0;
            for(String line;(line=br.readLine())!=null;) vocab.put(line,i++);
        }
        try(OrtSession.SessionOptions opts=new OrtSession.SessionOptions()) {
            opts.setIntraOpNumThreads(2);
            opts.setInterOpNumThreads(1);
            session=env.createSession(model,opts);
        }
    }
    private long[] tokens(String s) {
        List<Integer> ids=new ArrayList<>();
        ids.add(101);
        String normalized=Normalizer.normalize(s.toLowerCase(Locale.ROOT),Normalizer.Form.NFD)
            .replaceAll("\\p{M}+","");
        Matcher words=Pattern.compile("[\\p{L}\\p{N}]+|[^\\s\\p{L}\\p{N}]").matcher(normalized);
        while(words.find() && ids.size()<39) {
            String word=words.group();
            int begin=0,start=ids.size();
            while(begin<word.length()) {
                int end=word.length();
                Integer piece=null;
                while(end>begin) {
                    piece=vocab.get((begin==0?"":"##")+word.substring(begin,end));
                    if(piece!=null) break;
                    end--;
                }
                if(piece==null) {
                    ids.subList(start,ids.size()).clear();
                    ids.add(100);
                    break;
                }
                ids.add(piece);
                begin=end;
            }
        }
        long[] out=new long[Math.min(39,ids.size())+1];
        for(int i=0;i<out.length-1;i++) out[i]=ids.get(i);
        out[out.length-1]=102;
        return out;
    }
    private float[][] encode(List<String> strings) throws Exception {
        int n=strings.size(),width=0;
        long[][] ids=new long[n][];
        for(int i=0;i<n;i++) { ids[i]=tokens(strings.get(i)); width=Math.max(width,ids[i].length); }
        long[][] masks=new long[n][width];
        for(int i=0;i<n;i++) {
            Arrays.fill(masks[i],0,ids[i].length,1);
            ids[i]=Arrays.copyOf(ids[i],width);
        }
        try(OnnxTensor a=OnnxTensor.createTensor(env,ids);
            OnnxTensor b=OnnxTensor.createTensor(env,masks);
            OnnxTensor c=OnnxTensor.createTensor(env,new long[n][width])) {
            Map<String,OnnxTensor> inputs=new HashMap<>();
            inputs.put("input_ids",a);
            inputs.put("attention_mask",b);
            inputs.put("token_type_ids",c);
            try(OrtSession.Result r=session.run(inputs)) {
                float[][][] h=(float[][][])r.get(0).getValue();
                float[][] out=new float[n][h[0][0].length];
                for(int i=0;i<n;i++){
                    for(int j=0;j<width && masks[i][j]!=0;j++)
                        for(int d=0;d<out[i].length;d++) out[i][d]+=h[i][j][d];
                    float norm=(float)Math.sqrt(Math.max(dot(out[i],out[i]),1e-10));
                    for(int d=0;d<out[i].length;d++) out[i][d]/=norm;
                }
                return out;
            }
        }
    }
    private static float dot(float[] a,float[] b){
        float sum=0;
        for(int i=0;i<a.length;i++) sum+=a[i]*b[i];
        return sum;
    }
    List<Integer> rank(String goal,List<String> labels) throws Exception {
        float[] q=encode(Collections.singletonList(goal))[0];
        float[] scores=new float[labels.size()];
        List<Integer> order=new ArrayList<>();
        for(int i=0;i<labels.size();i+=6) {
            if(Thread.currentThread().isInterrupted()) throw new InterruptedException();
            float[][] vectors=encode(labels.subList(i,Math.min(i+6,labels.size())));
            for(int j=0;j<vectors.length;j++){
                scores[i+j]=dot(q,vectors[j]);
                order.add(i+j);
            }
        }
        order.sort((a,b)->Float.compare(scores[b],scores[a]));
        return order;
    }
    public void close() throws OrtException { session.close(); }
}
