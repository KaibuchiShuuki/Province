package com.mcprovince.core;
import java.awt.geom.*;
import java.util.*;
public class ContourTest {
    private static void verify(boolean ok) { if (!ok) throw new AssertionError(); }
    public static void main(String... args) {
        Path2D.Double path = new Path2D.Double();
        for(int i=0;i<23000;i++) path.append(new Rectangle2D.Double(i%2, i, 1500, 1),false);
        VectorShape shape=VectorShape.of(path);
        int seams=0;
        for(double[] edge:shape.segments()) {
            if(edge[1]==edge[3] && edge[1]>0 && edge[1]<23000 && Math.abs(edge[2]-edge[0])>1) seams++;
        }
        System.out.printf("Java %s: labels=%d, seams=%d, area=%.0f%n",System.getProperty("java.version"),shape.labelParts().size(),seams,shape.measure());
        verify(shape.labelParts().size()==1 && seams==0 && shape.measure()==34500000);
        VectorShape restored=VectorCodec.decode(VectorCodec.encode(shape));
        verify(restored.measure()==shape.measure() && restored.labelParts().size()==1);
        restored.subtract(VectorShape.ofRect(20,50,200,2000));
        verify(!restored.contains(60,80) && restored.labelParts().size()==1);
        restored.add(VectorShape.ofRect(40,100,60,200));
        verify(restored.labelParts().size()==2 && restored.contains(50,150));
        var joined=ContourJoiner.join(List.of(new double[]{0,0,0,5,10,5,10,0},new double[]{2,5,2,10,12,10,12,5}));
        verify(joined.size()==1 && ContourJoiner.signedArea(joined.get(0))==-100);
        verify(ContourJoiner.join(List.of(new double[]{0,0,0,5,5,5,5,0},new double[]{5,5,5,8,8,8,8,5})).size()==2);
        MagicTest.main();
        WaterTest.main();
        System.out.println("OK");
    }
}
