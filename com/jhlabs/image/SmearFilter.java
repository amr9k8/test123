package com.jhlabs.image;

import java.awt.Rectangle;
import java.util.Date;
import java.util.Random;

public class SmearFilter extends WholeImageFilter {
   public static final int CROSSES = 0;
   public static final int LINES = 1;
   public static final int CIRCLES = 2;
   public static final int SQUARES = 3;
   private Colormap colormap = new LinearColormap();
   private float angle = 0.0F;
   private float density = 0.5F;
   private float scatter = 0.0F;
   private int distance = 8;
   private Random randomGenerator;
   private long seed = 567L;
   private int shape = 1;
   private float mix = 0.5F;
   private int fadeout = 0;
   private boolean background = false;

   public SmearFilter() {
      this.randomGenerator = new Random();
   }

   public void setShape(int shape) {
      this.shape = shape;
   }

   public int getShape() {
      return this.shape;
   }

   public void setDistance(int distance) {
      this.distance = distance;
   }

   public int getDistance() {
      return this.distance;
   }

   public void setDensity(float density) {
      this.density = density;
   }

   public float getDensity() {
      return this.density;
   }

   public void setScatter(float scatter) {
      this.scatter = scatter;
   }

   public float getScatter() {
      return this.scatter;
   }

   public void setAngle(float angle) {
      this.angle = angle;
   }

   public float getAngle() {
      return this.angle;
   }

   public void setMix(float mix) {
      this.mix = mix;
   }

   public float getMix() {
      return this.mix;
   }

   public void setFadeout(int fadeout) {
      this.fadeout = fadeout;
   }

   public int getFadeout() {
      return this.fadeout;
   }

   public void setBackground(boolean background) {
      this.background = background;
   }

   public boolean getBackground() {
      return this.background;
   }

   public void randomize() {
      this.seed = new Date().getTime();
   }

   private float random(float low, float high) {
      return low + (high - low) * this.randomGenerator.nextFloat();
   }

   @Override
   protected int[] filterPixels(int width, int height, int[] inPixels, Rectangle transformedSpace) {
      int[] outPixels = new int[width * height];
      this.randomGenerator.setSeed(this.seed);
      float sinAngle = (float)Math.sin(this.angle);
      float cosAngle = (float)Math.cos(this.angle);
      int i = 0;

      for (int y = 0; y < height; y++) {
         for (int x = 0; x < width; x++) {
            outPixels[i] = this.background ? -1 : inPixels[i];
            i++;
         }
      }

      switch (this.shape) {
         case 0:
            int numShapes = (int)(2.0F * this.density * width * height / (this.distance + 1));

            for (int var30 = 0; var30 < numShapes; var30++) {
               int xx = (this.randomGenerator.nextInt() & 2147483647) % width;
               int yx = (this.randomGenerator.nextInt() & 2147483647) % height;
               int lengthx = this.randomGenerator.nextInt() % this.distance + 1;
               int rgbx = inPixels[yx * width + xx];

               for (int x1x = xx - lengthx; x1x < xx + lengthx + 1; x1x++) {
                  if (x1x >= 0 && x1x < width) {
                     int rgb2 = this.background ? -1 : outPixels[yx * width + x1x];
                     outPixels[yx * width + x1x] = ImageMath.mixColors(this.mix, rgb2, rgbx);
                  }
               }

               for (int y1x = yx - lengthx; y1x < yx + lengthx + 1; y1x++) {
                  if (y1x >= 0 && y1x < height) {
                     int rgb2 = this.background ? -1 : outPixels[y1x * width + xx];
                     outPixels[y1x * width + xx] = ImageMath.mixColors(this.mix, rgb2, rgbx);
                  }
               }
            }
            break;
         case 1:
            int var31 = (int)(2.0F * this.density * width * height / 2.0F);

            for (int var29 = 0; var29 < var31; var29++) {
               int sx = (this.randomGenerator.nextInt() & 2147483647) % width;
               int sy = (this.randomGenerator.nextInt() & 2147483647) % height;
               int rgb = inPixels[sy * width + sx];
               int length = (this.randomGenerator.nextInt() & 2147483647) % this.distance;
               int dx = (int)(length * cosAngle);
               int dy = (int)(length * sinAngle);
               int x0 = sx - dx;
               int y0 = sy - dy;
               int x1 = sx + dx;
               int y1 = sy + dy;
               int ddx;
               if (x1 < x0) {
                  ddx = -1;
               } else {
                  ddx = 1;
               }

               int ddy;
               if (y1 < y0) {
                  ddy = -1;
               } else {
                  ddy = 1;
               }

               dx = x1 - x0;
               dy = y1 - y0;
               dx = Math.abs(dx);
               dy = Math.abs(dy);
               int x = x0;
               int y = y0;
               if (x0 < width && x0 >= 0 && y0 < height && y0 >= 0) {
                  int rgb2 = this.background ? -1 : outPixels[y0 * width + x0];
                  outPixels[y0 * width + x0] = ImageMath.mixColors(this.mix, rgb2, rgb);
               }

               if (Math.abs(dx) > Math.abs(dy)) {
                  int d = 2 * dy - dx;
                  int incrE = 2 * dy;
                  int incrNE = 2 * (dy - dx);

                  while (x != x1) {
                     if (d <= 0) {
                        d += incrE;
                     } else {
                        d += incrNE;
                        y += ddy;
                     }

                     x += ddx;
                     if (x < width && x >= 0 && y < height && y >= 0) {
                        int rgb2 = this.background ? -1 : outPixels[y * width + x];
                        outPixels[y * width + x] = ImageMath.mixColors(this.mix, rgb2, rgb);
                     }
                  }
               } else {
                  int d = 2 * dx - dy;
                  int incrE = 2 * dx;
                  int incrNE = 2 * (dx - dy);

                  while (y != y1) {
                     if (d <= 0) {
                        d += incrE;
                     } else {
                        d += incrNE;
                        x += ddx;
                     }

                     y += ddy;
                     if (x < width && x >= 0 && y < height && y >= 0) {
                        int rgb2 = this.background ? -1 : outPixels[y * width + x];
                        outPixels[y * width + x] = ImageMath.mixColors(this.mix, rgb2, rgb);
                     }
                  }
               }
            }
            break;
         case 2:
         case 3:
            int radius = this.distance + 1;
            int radius2 = radius * radius;
            int numShapes = (int)(2.0F * this.density * width * height / radius);

            for (int var28 = 0; var28 < numShapes; var28++) {
               int sx = (this.randomGenerator.nextInt() & 2147483647) % width;
               int sy = (this.randomGenerator.nextInt() & 2147483647) % height;
               int rgb = inPixels[sy * width + sx];

               for (int x = sx - radius; x < sx + radius + 1; x++) {
                  for (int y = sy - radius; y < sy + radius + 1; y++) {
                     int f;
                     if (this.shape == 2) {
                        f = (x - sx) * (x - sx) + (y - sy) * (y - sy);
                     } else {
                        f = 0;
                     }

                     if (x >= 0 && x < width && y >= 0 && y < height && f <= radius2) {
                        int rgb2 = this.background ? -1 : outPixels[y * width + x];
                        outPixels[y * width + x] = ImageMath.mixColors(this.mix, rgb2, rgb);
                     }
                  }
               }
            }
      }

      return outPixels;
   }

   @Override
   public String toString() {
      return "Effects/Smear...";
   }
}
