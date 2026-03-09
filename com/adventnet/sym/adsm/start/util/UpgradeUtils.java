package com.adventnet.sym.adsm.start.util;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import javax.activation.DataSource;

public class UpgradeUtils implements DataSource {
   private InputStream is;
   private String typ;

   public UpgradeUtils(InputStream inputstream, String s) {
      this.is = inputstream;
      this.typ = s;
   }

   public InputStream getInputStream() throws IOException {
      return this.is;
   }

   public OutputStream getOutputStream() throws IOException {
      return null;
   }

   public String getContentType() {
      return this.typ;
   }

   public String getName() {
      return null;
   }
}
