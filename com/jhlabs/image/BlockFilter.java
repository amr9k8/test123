package com.jhlabs.image;

public class BlockFilter extends TransformFilter {
   private int blockSize = 2;

   public void setBlockSize(int blockSize) {
      this.blockSize = blockSize;
   }

   public int getBlockSize() {
      return this.blockSize;
   }

   @Override
   protected void transformInverse(int x, int y, float[] out) {
      out[0] = x / this.blockSize * this.blockSize;
      out[1] = y / this.blockSize * this.blockSize;
   }

   @Override
   public String toString() {
      return "Stylize/Mosaic...";
   }
}
