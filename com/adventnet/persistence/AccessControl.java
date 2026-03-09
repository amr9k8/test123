package com.adventnet.persistence;

public interface AccessControl {
   int READ = 0;
   int WRITE = 1;
   int SHARE = 2;
   int EXPORT = 3;
   int IMPORT = 4;

   boolean isResourceAllowed(long var1, long var3, Object var5, int var6);
}
