package com.jhlabs.image;

public class CurvesFilter extends TransferFilter {
   private CurvesFilter.Curve[] curves = new CurvesFilter.Curve[1];

   public CurvesFilter() {
      this.curves = new CurvesFilter.Curve[3];
      this.curves[0] = new CurvesFilter.Curve();
      this.curves[1] = new CurvesFilter.Curve();
      this.curves[2] = new CurvesFilter.Curve();
   }

   @Override
   protected void initialize() {
      this.initialized = true;
      if (this.curves.length == 1) {
         this.rTable = this.gTable = this.bTable = this.curves[0].makeTable();
      } else {
         this.rTable = this.curves[0].makeTable();
         this.gTable = this.curves[1].makeTable();
         this.bTable = this.curves[2].makeTable();
      }
   }

   public void setCurve(CurvesFilter.Curve curve) {
      this.curves = new CurvesFilter.Curve[]{curve};
      this.initialized = false;
   }

   public void setCurves(CurvesFilter.Curve[] curves) {
      if (curves != null && (curves.length == 1 || curves.length == 3)) {
         this.curves = curves;
         this.initialized = false;
      } else {
         throw new IllegalArgumentException("Curves must be length 1 or 3");
      }
   }

   public CurvesFilter.Curve[] getCurves() {
      return this.curves;
   }

   @Override
   public String toString() {
      return "Colors/Curves...";
   }

   public static class Curve {
      public float[] x;
      public float[] y;

      public Curve() {
         this.x = new float[]{0.0F, 1.0F};
         this.y = new float[]{0.0F, 1.0F};
      }

      public Curve(CurvesFilter.Curve curve) {
         this.x = (float[])curve.x.clone();
         this.y = (float[])curve.y.clone();
      }

      public int addKnot(float kx, float ky) {
         int pos = -1;
         int numKnots = this.x.length;
         float[] nx = new float[numKnots + 1];
         float[] ny = new float[numKnots + 1];
         int j = 0;

         for (int i = 0; i < numKnots; i++) {
            if (pos == -1 && this.x[i] > kx) {
               pos = j;
               nx[j] = kx;
               ny[j] = ky;
               j++;
            }

            nx[j] = this.x[i];
            ny[j] = this.y[i];
            j++;
         }

         if (pos == -1) {
            pos = j;
            nx[j] = kx;
            ny[j] = ky;
         }

         this.x = nx;
         this.y = ny;
         return pos;
      }

      public void removeKnot(int n) {
         int numKnots = this.x.length;
         if (numKnots > 2) {
            float[] nx = new float[numKnots - 1];
            float[] ny = new float[numKnots - 1];
            int j = 0;

            for (int i = 0; i < numKnots - 1; i++) {
               if (i == n) {
                  j++;
               }

               nx[i] = this.x[j];
               ny[i] = this.y[j];
               j++;
            }

            this.x = nx;
            this.y = ny;

            for (int i = 0; i < this.x.length; i++) {
               System.out.println(i + ": " + this.x[i] + " " + this.y[i]);
            }
         }
      }

      private void sortKnots() {
         int numKnots = this.x.length;

         for (int i = 1; i < numKnots - 1; i++) {
            for (int j = 1; j < i; j++) {
               if (this.x[i] < this.x[j]) {
                  float t = this.x[i];
                  this.x[i] = this.x[j];
                  this.x[j] = t;
                  t = this.y[i];
                  this.y[i] = this.y[j];
                  this.y[j] = t;
               }
            }
         }
      }

      protected int[] makeTable() {
         int numKnots = this.x.length;
         float[] nx = new float[numKnots + 2];
         float[] ny = new float[numKnots + 2];
         System.arraycopy(this.x, 0, nx, 1, numKnots);
         System.arraycopy(this.y, 0, ny, 1, numKnots);
         nx[0] = nx[1];
         ny[0] = ny[1];
         nx[numKnots + 1] = nx[numKnots];
         ny[numKnots + 1] = ny[numKnots];
         int[] table = new int[256];

         for (int i = 0; i < 1024; i++) {
            float f = i / 1024.0F;
            int x = (int)(255.0F * ImageMath.spline(f, nx.length, nx) + 0.5F);
            int y = (int)(255.0F * ImageMath.spline(f, nx.length, ny) + 0.5F);
            x = ImageMath.clamp(x, 0, 255);
            y = ImageMath.clamp(y, 0, 255);
            table[x] = y;
         }

         return table;
      }
   }
}
