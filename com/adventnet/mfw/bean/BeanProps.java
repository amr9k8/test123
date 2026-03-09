package com.adventnet.mfw.bean;

public class BeanProps {
   private Object beanObj = null;
   private int txType = -1;

   public BeanProps(Object beanObj, int txType) {
      this.beanObj = beanObj;
      this.txType = txType;
   }

   public Object getObject() {
      return this.beanObj;
   }

   public int getTx() {
      return this.txType;
   }

   public static void main(String[] args) {
      System.out.println("::");
   }
}
