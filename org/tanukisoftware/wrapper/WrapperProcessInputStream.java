package org.tanukisoftware.wrapper;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;

public class WrapperProcessInputStream extends InputStream {
   private long m_ptr;
   private boolean m_closed;
   private ByteArrayInputStream m_bais;
   private boolean m_read;
   private volatile boolean m_terminated;
   private volatile boolean m_checkTerminated;
   private Object m_readSm = new Object();

   private WrapperProcessInputStream() {
   }

   private native int nativeRead(boolean var1);

   private native void nativeClose();

   private native int nativeRead2(byte[] var1, int var2, int var3);

   public void close() throws IOException {
      synchronized (this) {
         if (!this.m_closed) {
            if (WrapperManager.isNativeLibraryOk()) {
               this.nativeClose();
            }

            this.m_closed = true;
         }
      }
   }

   public boolean markSupported() {
      return false;
   }

   public boolean ready() {
      synchronized (this) {
         return !this.m_closed || this.m_bais != null && this.m_bais.available() > 0;
      }
   }

   public int read() throws IOException {
      if (!this.m_read) {
         synchronized (this.m_readSm) {
            this.m_read = true;
         }
      }

      synchronized (this) {
         if (!this.m_closed && WrapperManager.isNativeLibraryOk()) {
            return this.nativeRead(true);
         } else if (this.m_bais != null) {
            return this.m_bais.read();
         } else {
            throw new IOException(WrapperManager.getRes().getString("Stream is closed."));
         }
      }
   }

   public int read(byte[] b) throws IOException {
      return this.read(b, 0, b.length);
   }

   public int read(byte[] b, int off, int len) throws IOException {
      if (!this.m_read) {
         synchronized (this.m_readSm) {
            this.m_read = true;
         }
      }

      synchronized (this) {
         if (b == null) {
            throw new NullPointerException();
         } else if (off < 0 || len < 0 || len > b.length - off) {
            throw new IndexOutOfBoundsException();
         } else if (len == 0) {
            return 0;
         } else if (!this.ready()) {
            return -1;
         } else {
            int result;
            if (!this.m_closed && WrapperManager.isNativeLibraryOk()) {
               result = this.nativeRead2(b, off, len);
            } else {
               if (this.m_bais == null) {
                  throw new IOException(WrapperManager.getRes().getString("Stream is closed."));
               }

               result = this.m_bais.read(b, off, len);
            }

            return result;
         }
      }
   }

   private void readAndCloseOpenFDs() {
      this.m_terminated = true;
      synchronized (this.m_readSm) {
         if (this.m_read) {
            return;
         }
      }

      synchronized (this) {
         if (!this.m_closed && WrapperManager.isNativeLibraryOk()) {
            try {
               byte[] buffer = new byte[1024];
               int count = 0;

               int msg;
               while ((msg = this.nativeRead(false)) != -1) {
                  if (count >= buffer.length) {
                     byte[] temp = new byte[buffer.length + 1024];
                     System.arraycopy(buffer, 0, temp, 0, buffer.length);
                     buffer = temp;
                  }

                  buffer[count++] = (byte)msg;
               }

               this.m_bais = new ByteArrayInputStream(buffer, 0, count);
               this.close();
            } catch (IOException var7) {
               System.out.println(WrapperManager.getRes().getString("WrapperProcessStream encountered a ReadError: "));
               var7.printStackTrace();
            }
         }
      }
   }
}
