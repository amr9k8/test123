package com.manageengine.ads.fw.common.util;

import java.io.IOException;
import java.io.InputStream;
import java.io.InvalidClassException;
import java.io.ObjectInputStream;
import java.io.ObjectStreamClass;
import java.util.Set;

public class WhitelistedObjectInputStream extends ObjectInputStream {
   public Set<String> whitelist;

   public WhitelistedObjectInputStream(InputStream inputStream, Set<String> wlist) throws IOException {
      super(inputStream);
      this.whitelist = wlist;
   }

   @Override
   protected Class<?> resolveClass(ObjectStreamClass streamClass) throws IOException, ClassNotFoundException {
      if (!this.whitelist.contains(streamClass.getName())) {
         throw new InvalidClassException("Unexpected serialized class", streamClass.getName());
      } else {
         return super.resolveClass(streamClass);
      }
   }
}
