package com.adventnet.tree;

public class TreeException extends Exception {
   public TreeException(String str, Exception cause) {
      super(str, cause);
   }

   public TreeException(String str) {
      super(str);
   }

   public TreeException(Exception e) {
      super(e);
   }
}
