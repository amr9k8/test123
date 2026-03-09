package com.zoho.waf.util.counter;

public interface Counter {
   Counter ZERO_COUNTER = () -> {
      return 0;
   };

   int getNext();
}
