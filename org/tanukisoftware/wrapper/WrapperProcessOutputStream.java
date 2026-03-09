package org.tanukisoftware.wrapper;

import java.io.IOException;
import java.io.OutputStream;

public class WrapperProcessOutputStream extends OutputStream {
   private long m_ptr;
   private boolean m_closed;

   private WrapperProcessOutputStream() {
   }

   private native void nativeWrite(int var1);

   private native void nativeClose();

   public void write(int b) throws IOException {
      synchronized (this) {
         if (!this.m_closed && WrapperManager.isNativeLibraryOk()) {
            this.nativeWrite(b);
         } else {
            throw new IOException(WrapperManager.getRes().getString("Stream is closed."));
         }
      }
   }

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
}
