package com.mcprovince.core;

import java.util.*;
import com.mcprovince.edit.*;

public final class WaterTest {
    static void check(boolean ok, String why) {
        if (!ok) throw new AssertionError(why);
    }

    static WaterScan.Result allWater(VectorShape s, int threshold) {
        return WaterScan.resolve(WaterScan.plan(s, () -> false), threshold, () -> false, n -> {});
    }

    static void randomFlood() {
        Random random = new Random(447);
        for (int trial=0; trial<40; trial++) {
            int n=36, threshold=trial%9, ox=(trial%3-1)*512-18, oz=trial%2==0?-18:494;
            VectorShape shape=VectorShape.ofRect(ox,oz,ox+n,oz+n);
            shape.subtract(VectorShape.ofRect(ox+20,oz+1,ox+23,oz+29));
            var tiles=WaterScan.plan(shape,()->false);
            boolean[][] water=new boolean[n][n], selected=new boolean[n][n];
            for (var t:tiles) {
                for (int p=t.mask.nextSetBit(0);p>=0;p=t.mask.nextSetBit(p+1)) {
                    int x=t.x+p%512-ox,z=t.z+p/512-oz;
                    check(shape.contains(x+ox+0.5,z+oz+0.5),"outside the mask");
                    if (random.nextDouble()<0.53) water[x][z]=true;
                    else t.mask.clear(p);
                }
            }
            int area=0,count=0;
            for (int z=0;z<n;z++) for (int x=0;x<n;x++) if(water[x][z]) {
                List<Integer> queue=new ArrayList<>();
                queue.add(z*n+x);water[x][z]=false;
                for(int i=0;i<queue.size();i++) {
                    int pos=queue.get(i);
                    for(int d:new int[]{-1,1,-n,n}) {
                        int q=pos+d;
                        if(q<0 || q>=n*n || Math.abs(q%n-pos%n)>1 || !water[q%n][q/n]) continue;
                        water[q%n][q/n]=false;
                        queue.add(q);
                    }
                }
                if(queue.size()>threshold) {
                    area+=queue.size();count++;
                    for(int p:queue) selected[p%n][p/n]=true;
                }
            }
            var result=WaterScan.resolve(tiles,threshold,()->false,m->{});
            check(result.lakes()==count && result.area()==area && result.cut().measure()==area,"components "+trial);
            for(int z=0;z<n;z++) for(int x=0;x<n;x++)
                check(result.cut().contains(ox+x+0.5,oz+z+0.5)==selected[x][z],"wrong cell");
        }
    }

    public static void main(String... args) {
        VectorShape s=VectorShape.ofRect(-5,-5,5,5);
        s.add(VectorShape.ofRect(5,5,8,8));
        check(allWater(s,9).area()==100,"diagonal or strict threshold");
        check(allWater(s,100).area()==0,"equal threshold");
        randomFlood();
        VectorShape wide=VectorShape.ofRect(-5000,-5000,5000,5000);
        check(allWater(wide,10000).area()==100_000_000L,"100 km2");
        try {
            WaterScan.plan(wide,()->true);
            throw new AssertionError("cancel");
        } catch(java.util.concurrent.CancellationException expected) {}
        ProvinceStore store=new ProvinceStore();
        Province p=store.create(-1,wide,"P","P","province",0);
        Province child=store.create(p.id(),VectorShape.ofRect(-3,-3,8,8),"A","A","province",0);
        Province grand=store.create(child.id(),VectorShape.ofRect(-3,-3,1,1),"B","B","province",0);
        ProvinceStore copy=store.detached();
        copy.applyDelta(copy.byId(p.id()),null,allWater(s,9).cut());
        check(copy.basedOn(store) && copy.byId(child.id()).shape().measure()==57
                && copy.byId(grand.id()).shape().isEmpty() && store.byId(grand.id()).shape().measure()==16,
                "cascade or snapshot isolation");
        p.setNameZh("changed");
        check(!copy.basedOn(store),"stale snapshot");
        for(int i=0;i<50;i++) {
            double[] a={i-30,10-i}, b={30-2*i,i%17};
            var fast=BlockSnap.brushStroke(List.of(a,b),i+1);
            var reference=BlockSnap.brushStroke(List.of(a,b,b),i+1);
            check(fast.measure()==reference.measure(),"brush area");
            fast.subtract(reference);
            check(fast.isEmpty(),"brush shape");
        }
        System.out.println("WaterTest PASS");
    }
}
