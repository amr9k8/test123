package com.jhlabs.image;

import java.awt.image.BufferedImage;

public class DiffuseFilter extends TransformFilter {
   private float[] sinTable;
   private float[] cosTable;
   private float scale = 4.0F;

   public DiffuseFilter() {
      this.setEdgeAction(1);
   }

   public void setScale(float scale) {
      this.scale = scale;
   }

   public float getScale() {
      return this.scale;
   }

   @Override
   protected void transformInverse(int x, int y, float[] out) {
      int angle = (int)(Math.random() * 255.0);
      float distance = (float)Math.random();
      out[0] = x + distance * this.sinTable[angle];
      out[1] = y + distance * this.cosTable[angle];
   }

   @Override
   public BufferedImage filter(BufferedImage src, BufferedImage dst) {
      this.sinTable = new float[256];
      this.cosTable = new float[256];

      for (int i = 0; i < 256; i++) {
         float angle = (float) (Math.PI * 2) * i / 256.0F;
         this.sinTable[i] = (float)(this.scale * Math.sin(angle));
         this.cosTable[i] = (float)(this.scale * Math.cos(angle));
      }

      return super.filter(src, dst);
   }

   @Override
   public String toString() {
      return "Distort/Diffuse...";
   }
}
