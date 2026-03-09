package javax.activation;

import java.io.IOException;
import java.io.PipedOutputStream;

final class DataHandler$1 implements Runnable {
   // $VF: synthetic field
   private final PipedOutputStream val$pos;
   // $VF: synthetic field
   private final DataHandler this$0;
   // $VF: synthetic field
   private final DataContentHandler val$fdch;

   // $VF: synthetic method
   DataHandler$1(DataContentHandler var1, PipedOutputStream var2, DataHandler var3) {
      this.val$fdch = var1;
      this.val$pos = var2;
      this.this$0 = var3;
   }

   public void run() {
      try {
         this.val$fdch.writeTo(DataHandler.access$0(this.this$0), DataHandler.access$1(this.this$0), this.val$pos);
      } catch (IOException var8) {
      } finally {
         try {
            this.val$pos.close();
         } catch (IOException var7) {
         }
      }
   }
}
