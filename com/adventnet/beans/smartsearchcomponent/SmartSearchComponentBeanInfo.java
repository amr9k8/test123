package com.adventnet.beans.smartsearchcomponent;

import java.awt.Image;
import java.beans.BeanDescriptor;
import java.beans.EventSetDescriptor;
import java.beans.MethodDescriptor;
import java.beans.PropertyDescriptor;
import java.beans.SimpleBeanInfo;

public class SmartSearchComponentBeanInfo extends SimpleBeanInfo {
   private static BeanDescriptor beanDescriptor = null;
   private static PropertyDescriptor[] properties = null;
   private static EventSetDescriptor[] eventSets = null;
   private static MethodDescriptor[] methods = null;
   private static Image iconColor16 = null;
   private static Image iconColor32 = null;
   private static Image iconMono16 = null;
   private static Image iconMono32 = null;
   private static String iconNameC16 = "/com/adventnet/beans/smartsearchcomponent/smartsearchcomponent.gif";
   private static String iconNameC32 = null;
   private static String iconNameM16 = null;
   private static String iconNameM32 = null;
   private static final int defaultPropertyIndex = -1;
   private static final int defaultEventIndex = -1;
   // $VF: synthetic field
   static Class class$com$adventnet$beans$smartsearchcomponent$SmartSearchComponent;

   private static BeanDescriptor getBdescriptor() {
      beanDescriptor = new BeanDescriptor(
         class$com$adventnet$beans$smartsearchcomponent$SmartSearchComponent == null
            ? (class$com$adventnet$beans$smartsearchcomponent$SmartSearchComponent = class$("com.adventnet.beans.smartsearchcomponent.SmartSearchComponent"))
            : class$com$adventnet$beans$smartsearchcomponent$SmartSearchComponent
      );
      beanDescriptor.setDisplayName("SmartSearchComponent");
      beanDescriptor.setValue("isContainer", Boolean.FALSE);
      return beanDescriptor;
   }

   private static PropertyDescriptor[] getPdescriptor() {
      return properties;
   }

   private static EventSetDescriptor[] getEdescriptor() {
      return eventSets;
   }

   private static MethodDescriptor[] getMdescriptor() {
      return methods;
   }

   public BeanDescriptor getBeanDescriptor() {
      return getBdescriptor();
   }

   public PropertyDescriptor[] getPropertyDescriptors() {
      return getPdescriptor();
   }

   public EventSetDescriptor[] getEventSetDescriptors() {
      return getEdescriptor();
   }

   public MethodDescriptor[] getMethodDescriptors() {
      return getMdescriptor();
   }

   public int getDefaultPropertyIndex() {
      return -1;
   }

   public int getDefaultEventIndex() {
      return -1;
   }

   public Image getIcon(int var1) {
      switch (var1) {
         case 1:
            if (iconNameC16 == null) {
               return null;
            }

            if (iconColor16 == null) {
               iconColor16 = this.loadImage(iconNameC16);
            }

            return iconColor16;
         case 2:
            if (iconNameC32 == null) {
               return null;
            }

            if (iconColor32 == null) {
               iconColor32 = this.loadImage(iconNameC32);
            }

            return iconColor32;
         case 3:
            if (iconNameM16 == null) {
               return null;
            }

            if (iconMono16 == null) {
               iconMono16 = this.loadImage(iconNameM16);
            }

            return iconMono16;
         case 4:
            if (iconNameM32 == null) {
               return null;
            }

            if (iconMono32 == null) {
               iconMono32 = this.loadImage(iconNameM32);
            }

            return iconMono32;
         default:
            return null;
      }
   }

   // $VF: synthetic method
   static Class class$(String var0) {
      try {
         return Class.forName(var0);
      } catch (ClassNotFoundException var2) {
         throw new NoClassDefFoundError(var2.getMessage());
      }
   }
}
