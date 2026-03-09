package com.jhlabs.image;

import com.jhlabs.composite.AddComposite;
import java.awt.AlphaComposite;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;

public class ShineFilter extends AbstractBufferedImageOp {
   private float radius = 5.0F;
   private float angle = (float) Math.PI * 7.0F / 4.0F;
   private float distance = 5.0F;
   private float bevel = 0.5F;
   private boolean shadowOnly = false;
   private int shineColor = -1;
   private float brightness = 0.2F;
   private float softness = 0.0F;

   public void setAngle(float angle) {
      this.angle = angle;
   }

   public float getAngle() {
      return this.angle;
   }

   public void setDistance(float distance) {
      this.distance = distance;
   }

   public float getDistance() {
      return this.distance;
   }

   public void setRadius(float radius) {
      this.radius = radius;
   }

   public float getRadius() {
      return this.radius;
   }

   public void setBevel(float bevel) {
      this.bevel = bevel;
   }

   public float getBevel() {
      return this.bevel;
   }

   public void setShineColor(int shineColor) {
      this.shineColor = shineColor;
   }

   public int getShineColor() {
      return this.shineColor;
   }

   public void setShadowOnly(boolean shadowOnly) {
      this.shadowOnly = shadowOnly;
   }

   public boolean getShadowOnly() {
      return this.shadowOnly;
   }

   public void setBrightness(float brightness) {
      this.brightness = brightness;
   }

   public float getBrightness() {
      return this.brightness;
   }

   public void setSoftness(float softness) {
      this.softness = softness;
   }

   public float getSoftness() {
      return this.softness;
   }

   @Override
   public BufferedImage filter(BufferedImage src, BufferedImage dst) {
      int width = src.getWidth();
      int height = src.getHeight();
      if (dst == null) {
         dst = this.createCompatibleDestImage(src, null);
      }

      float xOffset = this.distance * (float)Math.cos(this.angle);
      float yOffset = -this.distance * (float)Math.sin(this.angle);
      new BufferedImage(width, height, 2);
      ErodeAlphaFilter s = new ErodeAlphaFilter(this.bevel * 10.0F, 0.75F, 0.1F);
      BufferedImage matte = s.filter(src, null);
      BufferedImage shineLayer = new BufferedImage(width, height, 2);
      Graphics2D g = shineLayer.createGraphics();
      g.setColor(new Color(this.shineColor));
      g.fillRect(0, 0, width, height);
      g.setComposite(AlphaComposite.DstIn);
      g.drawRenderedImage(matte, null);
      g.setComposite(AlphaComposite.DstOut);
      g.translate((double)xOffset, (double)yOffset);
      g.drawRenderedImage(matte, null);
      g.dispose();
      shineLayer = new GaussianFilter(this.radius).filter(shineLayer, null);
      shineLayer = new RescaleFilter(3.0F * this.brightness).filter(shineLayer, shineLayer);
      g = dst.createGraphics();
      g.drawRenderedImage(src, null);
      g.setComposite(new AddComposite(1.0F));
      g.drawRenderedImage(shineLayer, null);
      g.dispose();
      return dst;
   }

   @Override
   public String toString() {
      return "Stylize/Shine...";
   }
}
