package com.jhlabs.image;

import com.jhlabs.math.Noise;
import java.awt.image.BufferedImage;

public class MarbleFilter extends TransformFilter {
   private float[] sinTable;
   private float[] cosTable;
   private float xScale = 4.0F;
   private float yScale = 4.0F;
   private float amount = 1.0F;
   private float turbulence = 1.0F;

   public MarbleFilter() {
      this.setEdgeAction(1);
   }

   public void setXScale(float xScale) {
      this.xScale = xScale;
   }

   public float getXScale() {
      return this.xScale;
   }

   public void setYScale(float yScale) {
      this.yScale = yScale;
   }

   public float getYScale() {
      return this.yScale;
   }

   public void setAmount(float amount) {
      this.amount = amount;
   }

   public float getAmount() {
      return this.amount;
   }

   public void setTurbulence(float turbulence) {
      this.turbulence = turbulence;
   }

   public float getTurbulence() {
      return this.turbulence;
   }

   private void initialize() {
      this.sinTable = new float[256];
      this.cosTable = new float[256];

      for (int i = 0; i < 256; i++) {
         float angle = (float) (Math.PI * 2) * i / 256.0F * this.turbulence;
         this.sinTable[i] = (float)(-this.yScale * Math.sin(angle));
         this.cosTable[i] = (float)(this.yScale * Math.cos(angle));
      }
   }

   private int displacementMap(int x, int y) {
      return PixelUtils.clamp((int)(127.0F * (1.0F + Noise.noise2(x / this.xScale, y / this.xScale))));
   }

   @Override
   protected void transformInverse(int x, int y, float[] out) {
      int displacement = this.displacementMap(x, y);
      out[0] = x + this.sinTable[displacement];
      out[1] = y + this.cosTable[displacement];
   }

   @Override
   public BufferedImage filter(BufferedImage src, BufferedImage dst) {
      this.initialize();
      return super.filter(src, dst);
   }

   @Override
   public String toString() {
      return "Distort/Marble...";
   }
}
