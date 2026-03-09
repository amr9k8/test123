package com.jhlabs.image;

import com.jhlabs.math.FFT;
import java.awt.image.BufferedImage;

public class LensBlurFilter extends AbstractBufferedImageOp {
   private float radius = 10.0F;
   private float bloom = 2.0F;
   private float bloomThreshold = 192.0F;
   private float angle = 0.0F;
   private int sides = 5;

   public void setRadius(float radius) {
      this.radius = radius;
   }

   public float getRadius() {
      return this.radius;
   }

   public void setSides(int sides) {
      this.sides = sides;
   }

   public int getSides() {
      return this.sides;
   }

   public void setBloom(float bloom) {
      this.bloom = bloom;
   }

   public float getBloom() {
      return this.bloom;
   }

   public void setBloomThreshold(float bloomThreshold) {
      this.bloomThreshold = bloomThreshold;
   }

   public float getBloomThreshold() {
      return this.bloomThreshold;
   }

   @Override
   public BufferedImage filter(BufferedImage src, BufferedImage dst) {
      int width = src.getWidth();
      int height = src.getHeight();
      int rows = 1;
      int cols = 1;
      int log2rows = 0;
      int log2cols = 0;
      int iradius = (int)Math.ceil(this.radius);
      int tileWidth = 128;
      int adjustedWidth = width + iradius * 2;
      int adjustedHeight = height + iradius * 2;
      tileWidth = iradius < 32 ? Math.min(128, width + 2 * iradius) : Math.min(256, width + 2 * iradius);
      int tileHeight = iradius < 32 ? Math.min(128, height + 2 * iradius) : Math.min(256, height + 2 * iradius);
      if (dst == null) {
         dst = new BufferedImage(width, height, 2);
      }

      while (rows < tileHeight) {
         rows *= 2;
         log2rows++;
      }

      while (cols < tileWidth) {
         cols *= 2;
         log2cols++;
      }

      int w = cols;
      int h = rows;
      tileWidth = cols;
      tileHeight = rows;
      FFT fft = new FFT(Math.max(log2rows, log2cols));
      int[] rgb = new int[cols * rows];
      float[][] mask = new float[2][cols * rows];
      float[][] gb = new float[2][cols * rows];
      float[][] ar = new float[2][cols * rows];
      double polyAngle = Math.PI / this.sides;
      double polyScale = 1.0 / Math.cos(polyAngle);
      double r2 = this.radius * this.radius;
      double rangle = Math.toRadians(this.angle);
      float total = 0.0F;
      int i = 0;

      for (int y = 0; y < h; y++) {
         for (int x = 0; x < w; x++) {
            double dx = x - w / 2.0F;
            double dy = y - h / 2.0F;
            double r = dx * dx + dy * dy;
            double f = r < r2 ? 1.0 : 0.0;
            if (f != 0.0) {
               r = Math.sqrt(r);
               if (this.sides != 0) {
                  double a = Math.atan2(dy, dx) + rangle;
                  a = ImageMath.mod(a, polyAngle * 2.0) - polyAngle;
                  f = Math.cos(a) * polyScale;
               } else {
                  f = 1.0;
               }

               f = f * r < this.radius ? 1.0 : 0.0;
            }

            total += (float)f;
            mask[0][i] = (float)f;
            mask[1][i] = 0.0F;
            i++;
         }
      }

      i = 0;

      for (int y = 0; y < h; y++) {
         for (int x = 0; x < w; x++) {
            mask[0][i] = mask[0][i] / total;
            i++;
         }
      }

      fft.transform2D(mask[0], mask[1], w, h, true);

      for (int tileY = -iradius; tileY < height; tileY += tileHeight - 2 * iradius) {
         for (int tileX = -iradius; tileX < width; tileX += tileWidth - 2 * iradius) {
            int tx = tileX;
            int ty = tileY;
            int tw = tileWidth;
            int th = tileHeight;
            int fx = 0;
            int fy = 0;
            if (tileX < 0) {
               tw = tileWidth + tileX;
               fx -= tileX;
               tx = 0;
            }

            if (tileY < 0) {
               th = tileHeight + tileY;
               fy -= tileY;
               ty = 0;
            }

            if (tx + tw > width) {
               tw = width - tx;
            }

            if (ty + th > height) {
               th = height - ty;
            }

            src.getRGB(tx, ty, tw, th, rgb, fy * w + fx, w);
            i = 0;

            for (int y = 0; y < h; y++) {
               int imageY = y + tileY;
               int j;
               if (imageY < 0) {
                  j = fy;
               } else if (imageY > height) {
                  j = fy + th - 1;
               } else {
                  j = y;
               }

               j *= w;

               for (int x = 0; x < w; x++) {
                  int imageX = x + tileX;
                  int k;
                  if (imageX < 0) {
                     k = fx;
                  } else if (imageX > width) {
                     k = fx + tw - 1;
                  } else {
                     k = x;
                  }

                  k += j;
                  ar[0][i] = rgb[k] >> 24 & 0xFF;
                  float r = rgb[k] >> 16 & 0xFF;
                  float g = rgb[k] >> 8 & 0xFF;
                  float b = rgb[k] & 0xFF;
                  if (r > this.bloomThreshold) {
                     r *= this.bloom;
                  }

                  if (g > this.bloomThreshold) {
                     g *= this.bloom;
                  }

                  if (b > this.bloomThreshold) {
                     b *= this.bloom;
                  }

                  ar[1][i] = r;
                  gb[0][i] = g;
                  gb[1][i] = b;
                  i++;
                  k++;
               }
            }

            fft.transform2D(ar[0], ar[1], cols, rows, true);
            fft.transform2D(gb[0], gb[1], cols, rows, true);
            i = 0;

            for (int y = 0; y < h; y++) {
               for (int x = 0; x < w; x++) {
                  float re = ar[0][i];
                  float im = ar[1][i];
                  float rem = mask[0][i];
                  float imm = mask[1][i];
                  ar[0][i] = re * rem - im * imm;
                  ar[1][i] = re * imm + im * rem;
                  re = gb[0][i];
                  im = gb[1][i];
                  gb[0][i] = re * rem - im * imm;
                  gb[1][i] = re * imm + im * rem;
                  i++;
               }
            }

            fft.transform2D(ar[0], ar[1], cols, rows, false);
            fft.transform2D(gb[0], gb[1], cols, rows, false);
            int row_flip = w >> 1;
            int col_flip = h >> 1;
            int index = 0;

            for (int y = 0; y < w; y++) {
               int ym = y ^ row_flip;
               int yi = ym * cols;

               for (int x = 0; x < w; x++) {
                  int xm = yi + (x ^ col_flip);
                  int a = (int)ar[0][xm];
                  int rx = (int)ar[1][xm];
                  int gx = (int)gb[0][xm];
                  int bx = (int)gb[1][xm];
                  if (rx > 255) {
                     rx = 255;
                  }

                  if (gx > 255) {
                     gx = 255;
                  }

                  if (bx > 255) {
                     bx = 255;
                  }

                  int argb = a << 24 | rx << 16 | gx << 8 | bx;
                  rgb[index++] = argb;
               }
            }

            tx = tileX + iradius;
            ty = tileY + iradius;
            tw = tileWidth - 2 * iradius;
            th = tileHeight - 2 * iradius;
            if (tx + tw > width) {
               tw = width - tx;
            }

            if (ty + th > height) {
               th = height - ty;
            }

            dst.setRGB(tx, ty, tw, th, rgb, iradius * w + iradius, w);
         }
      }

      return dst;
   }

   @Override
   public String toString() {
      return "Blur/Lens Blur...";
   }
}
