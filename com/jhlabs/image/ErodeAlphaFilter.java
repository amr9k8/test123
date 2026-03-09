package com.jhlabs.image;

import java.awt.image.BufferedImage;

public class ErodeAlphaFilter extends PointFilter {
   private float threshold;
   private float softness = 0.0F;
   protected float radius = 5.0F;
   private float lowerThreshold;
   private float upperThreshold;

   public ErodeAlphaFilter() {
      this(3.0F, 0.75F, 0.0F);
   }

   public ErodeAlphaFilter(float radius, float threshold, float softness) {
      this.radius = radius;
      this.threshold = threshold;
      this.softness = softness;
   }

   public void setRadius(float radius) {
      this.radius = radius;
   }

   public float getRadius() {
      return this.radius;
   }

   public void setThreshold(float threshold) {
      this.threshold = threshold;
   }

   public float getThreshold() {
      return this.threshold;
   }

   public void setSoftness(float softness) {
      this.softness = softness;
   }

   public float getSoftness() {
      return this.softness;
   }

   @Override
   public BufferedImage filter(BufferedImage src, BufferedImage dst) {
      dst = new GaussianFilter((int)this.radius).filter(src, null);
      this.lowerThreshold = 255.0F * (this.threshold - this.softness * 0.5F);
      this.upperThreshold = 255.0F * (this.threshold + this.softness * 0.5F);
      return super.filter(dst, dst);
   }

   @Override
   public int filterRGB(int x, int y, int rgb) {
      int a = rgb >> 24 & 0xFF;
      int r = rgb >> 16 & 0xFF;
      int g = rgb >> 8 & 0xFF;
      int b = rgb & 0xFF;
      if (a == 255) {
         return -1;
      } else {
         float f = ImageMath.smoothStep(this.lowerThreshold, this.upperThreshold, a);
         a = (int)(f * 255.0F);
         if (a < 0) {
            a = 0;
         } else if (a > 255) {
            a = 255;
         }

         return a << 24 | 16777215;
      }
   }

   @Override
   public String toString() {
      return "Alpha/Erode...";
   }
}
