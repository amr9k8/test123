package com.zoho.waf.agent.tip;

import java.io.File;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel.MapMode;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class BufferReader {
   private static final String MODE = "r";
   private static final int INITIAL_BUFFER_POSITION = 0;
   private final RandomAccessFile file;
   private final ByteBuffer buffer;
   private final long fileSize;
   private final int indicatorSize;

   public BufferReader(File f, int byteSize, boolean containsMetaData) throws IOException {
      this.indicatorSize = byteSize + (containsMetaData ? 2 : 0);
      this.file = new RandomAccessFile(f, "r");
      this.fileSize = this.file.getChannel().size();
      this.buffer = this.file.getChannel().map(MapMode.READ_ONLY, 0L, this.fileSize);
   }

   public BufferReader(File f, int byteSize, int metaCount) throws IOException {
      this.indicatorSize = byteSize + metaCount;
      this.file = new RandomAccessFile(f, "r");
      this.fileSize = this.file.getChannel().size();
      this.buffer = this.file.getChannel().map(MapMode.READ_ONLY, 0L, this.fileSize);
   }

   public List<Byte> search(byte[] bytes) {
      long low = 0L;
      long high = this.fileSize / this.indicatorSize - 1L;
      return this.searchIndicator(low, high, bytes);
   }

   private List<Byte> searchIndicator(long low, long high, byte[] bytes) {
      while (low <= high) {
         long mid = (low + (high - low) / 2L) * this.indicatorSize;
         if (this.compare(bytes, (int)mid) == 0) {
            return this.getType(this.buffer.get((int)mid + (this.indicatorSize - 2)), this.buffer.get((int)mid + (this.indicatorSize - 1)));
         }

         if (this.compare(bytes, (int)mid) < 0) {
            low = mid / this.indicatorSize + 1L;
         } else {
            high = mid / this.indicatorSize - 1L;
         }
      }

      return Collections.emptyList();
   }

   private int compare(byte[] bytes, int index) {
      for (int i = 0; i < this.indicatorSize - 2; i++) {
         if (this.buffer.get(index) < bytes[i]) {
            return -1;
         }

         if (this.buffer.get(index) > bytes[i]) {
            return 1;
         }

         index++;
      }

      return 0;
   }

   private List<Byte> getType(byte type, byte confScore) {
      List<Byte> result = new ArrayList<>();
      result.add(type);
      result.add(confScore);
      return result;
   }
}
