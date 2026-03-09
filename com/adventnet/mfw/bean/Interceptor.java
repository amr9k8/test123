package com.adventnet.mfw.bean;

import com.adventnet.persistence.DataObject;

public interface Interceptor {
   void initialize(DataObject var1) throws Throwable;

   Object invoke(Object var1) throws Throwable;

   Interceptor getNext();

   void setNext(Interceptor var1) throws Throwable;
}
