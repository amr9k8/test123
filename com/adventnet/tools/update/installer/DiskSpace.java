package com.adventnet.tools.update.installer;

import java.io.File;

public final class DiskSpace {
   private static DiskSpace space = null;

   public static DiskSpace getInstance() {
      if (space == null) {
         space = new DiskSpace();
      }

      return space;
   }

   public long getFreeSpace(String drive) {
      try {
         File fl = new File(drive);
         return fl.getUsableSpace();
      } catch (Exception var3) {
         var3.printStackTrace();
         return 0L;
      }
   }
}
