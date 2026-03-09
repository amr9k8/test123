package com.jhlabs.image;

import java.awt.image.BufferedImage;

public class PolarFilter extends TransformFilter {
   public static final int RECT_TO_POLAR = 0;
   public static final int POLAR_TO_RECT = 1;
   public static final int INVERT_IN_CIRCLE = 2;
   private int type;
   private float width;
   private float height;
   private float centreX;
   private float centreY;
   private float radius;

   public PolarFilter() {
      this(0);
   }

   public PolarFilter(int type) {
      this.type = type;
      this.setEdgeAction(1);
   }

   @Override
   public BufferedImage filter(BufferedImage src, BufferedImage dst) {
      this.width = src.getWidth();
      this.height = src.getHeight();
      this.centreX = this.width / 2.0F;
      this.centreY = this.height / 2.0F;
      this.radius = Math.max(this.centreY, this.centreX);
      return super.filter(src, dst);
   }

   public void setType(int type) {
      this.type = type;
   }

   public int getType() {
      return this.type;
   }

   private float sqr(float x) {
      return x * x;
   }

   @Override
   protected void transformInverse(int x, int y, float[] out) {
      float r = 0.0F;
      switch (this.type) {
         case 0:
            float thetax = 0.0F;
            if (x >= this.centreX) {
               if (y > this.centreY) {
                  thetax = (float) Math.PI - (float)Math.atan((x - this.centreX) / (y - this.centreY));
                  r = (float)Math.sqrt(this.sqr(x - this.centreX) + this.sqr(y - this.centreY));
               } else if (y < this.centreY) {
                  thetax = (float)Math.atan((x - this.centreX) / (this.centreY - y));
                  r = (float)Math.sqrt(this.sqr(x - this.centreX) + this.sqr(this.centreY - y));
               } else {
                  thetax = (float) (Math.PI / 2);
                  r = x - this.centreX;
               }
            } else if (x < this.centreX) {
               if (y < this.centreY) {
                  thetax = (float) (Math.PI * 2) - (float)Math.atan((this.centreX - x) / (this.centreY - y));
                  r = (float)Math.sqrt(this.sqr(this.centreX - x) + this.sqr(this.centreY - y));
               } else if (y > this.centreY) {
                  thetax = (float) Math.PI + (float)Math.atan((this.centreX - x) / (y - this.centreY));
                  r = (float)Math.sqrt(this.sqr(this.centreX - x) + this.sqr(y - this.centreY));
               } else {
                  thetax = (float) (Math.PI * 3.0 / 2.0);
                  r = this.centreX - x;
               }
            }

            float mx;
            if (x != this.centreX) {
               mx = Math.abs((y - this.centreY) / (x - this.centreX));
            } else {
               mx = 0.0F;
            }

            if (mx <= this.height / this.width) {
               if (x == this.centreX) {
                  float xmax = 0.0F;
                  float ymax = this.centreY;
               } else {
                  float xmax = this.centreX;
                  float ymax = mx * xmax;
               }
            } else {
               float ymax = this.centreY;
               float xmax = ymax / mx;
            }

            out[0] = this.width - 1.0F - (this.width - 1.0F) / (float) (Math.PI * 2) * thetax;
            out[1] = this.height * r / this.radius;
            break;
         case 1:
            float theta = x / this.width * (float) (Math.PI * 2);
            float theta2;
            if (theta >= (float) (Math.PI * 3.0 / 2.0)) {
               theta2 = (float) (Math.PI * 2) - theta;
            } else if (theta >= (float) Math.PI) {
               theta2 = theta - (float) Math.PI;
            } else if (theta >= (float) (Math.PI / 2)) {
               theta2 = (float) Math.PI - theta;
            } else {
               theta2 = theta;
            }

            float t = (float)Math.tan(theta2);
            float m;
            if (t != 0.0F) {
               m = 1.0F / t;
            } else {
               m = 0.0F;
            }

            if (m <= this.height / this.width) {
               if (theta2 == 0.0F) {
                  float xmax = 0.0F;
                  float ymax = this.centreY;
               } else {
                  float xmax = this.centreX;
                  float ymax = m * xmax;
               }
            } else {
               float ymax = this.centreY;
               float xmax = ymax / m;
            }

            r = this.radius * (y / this.height);
            float nx = -r * (float)Math.sin(theta2);
            float ny = r * (float)Math.cos(theta2);
            if (theta >= (float) (Math.PI * 3.0 / 2.0)) {
               out[0] = this.centreX - nx;
               out[1] = this.centreY - ny;
            } else if (theta >= Math.PI) {
               out[0] = this.centreX - nx;
               out[1] = this.centreY + ny;
            } else if (theta >= Math.PI / 2) {
               out[0] = this.centreX + nx;
               out[1] = this.centreY + ny;
            } else {
               out[0] = this.centreX + nx;
               out[1] = this.centreY - ny;
            }
            break;
         case 2:
            float dx = x - this.centreX;
            float dy = y - this.centreY;
            float distance2 = dx * dx + dy * dy;
            out[0] = this.centreX + this.centreX * this.centreX * dx / distance2;
            out[1] = this.centreY + this.centreY * this.centreY * dy / distance2;
      }
   }

   @Override
   public String toString() {
      return "Distort/Polar Coordinates...";
   }
}
