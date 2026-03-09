package com.adventnet.idioms.treetablenavigator;

import java.awt.Image;
import java.beans.BeanDescriptor;
import java.beans.EventSetDescriptor;
import java.beans.IndexedPropertyDescriptor;
import java.beans.IntrospectionException;
import java.beans.MethodDescriptor;
import java.beans.PropertyDescriptor;
import java.beans.SimpleBeanInfo;

public class TreeTableNavigatorBeanInfo extends SimpleBeanInfo {
   private static final int PROPERTY_propertyDescriptors = 0;
   private static final int PROPERTY_beanDescriptor = 1;
   private static final int PROPERTY_defaultPropertyIndex = 2;
   private static final int PROPERTY_eventSetDescriptors = 3;
   private static final int PROPERTY_defaultEventIndex = 4;
   private static final int PROPERTY_additionalBeanInfo = 5;
   private static final int PROPERTY_methodDescriptors = 6;
   private static final int PROPERTY_icon = 7;
   private static final int METHOD_loadImage0 = 0;
   private static Image iconColor16 = null;
   private static Image iconColor32 = null;
   private static Image iconMono16 = null;
   private static Image iconMono32 = null;
   private static String iconNameC16 = "/com/adventnet/idioms/treetablenavigator/tree_tablenav_16.gif";
   private static String iconNameC32 = null;
   private static String iconNameM16 = null;
   private static String iconNameM32 = null;
   private static final int defaultPropertyIndex = -1;
   private static final int defaultEventIndex = -1;
   // $VF: synthetic field
   static Class class$com$adventnet$idioms$treetablenavigator$TreeTableNavigatorBeanInfo;
   // $VF: synthetic field
   static Class class$com$adventnet$idioms$treetablenavigator$TreeTableNavigator;
   // $VF: synthetic field
   static Class class$java$lang$String;

   private static BeanDescriptor getBdescriptor() {
      new BeanDescriptor(
         class$com$adventnet$idioms$treetablenavigator$TreeTableNavigatorBeanInfo == null
            ? (
               class$com$adventnet$idioms$treetablenavigator$TreeTableNavigatorBeanInfo = class$(
                  "com.adventnet.idioms.treetablenavigator.TreeTableNavigatorBeanInfo"
               )
            )
            : class$com$adventnet$idioms$treetablenavigator$TreeTableNavigatorBeanInfo,
         null
      );
      BeanDescriptor var0 = new BeanDescriptor(
         class$com$adventnet$idioms$treetablenavigator$TreeTableNavigator == null
            ? (class$com$adventnet$idioms$treetablenavigator$TreeTableNavigator = class$("com.adventnet.idioms.treetablenavigator.TreeTableNavigator"))
            : class$com$adventnet$idioms$treetablenavigator$TreeTableNavigator
      );
      var0.setDisplayName("TreeTableNavigator");
      var0.setValue("isContainer", Boolean.FALSE);
      return var0;
   }

   private static PropertyDescriptor[] getPdescriptor() {
      PropertyDescriptor[] var0 = new PropertyDescriptor[8];

      try {
         var0[0] = new PropertyDescriptor(
            "propertyDescriptors",
            class$com$adventnet$idioms$treetablenavigator$TreeTableNavigatorBeanInfo == null
               ? (
                  class$com$adventnet$idioms$treetablenavigator$TreeTableNavigatorBeanInfo = class$(
                     "com.adventnet.idioms.treetablenavigator.TreeTableNavigatorBeanInfo"
                  )
               )
               : class$com$adventnet$idioms$treetablenavigator$TreeTableNavigatorBeanInfo,
            "getPropertyDescriptors",
            null
         );
         var0[1] = new PropertyDescriptor(
            "beanDescriptor",
            class$com$adventnet$idioms$treetablenavigator$TreeTableNavigatorBeanInfo == null
               ? (
                  class$com$adventnet$idioms$treetablenavigator$TreeTableNavigatorBeanInfo = class$(
                     "com.adventnet.idioms.treetablenavigator.TreeTableNavigatorBeanInfo"
                  )
               )
               : class$com$adventnet$idioms$treetablenavigator$TreeTableNavigatorBeanInfo,
            "getBeanDescriptor",
            null
         );
         var0[2] = new PropertyDescriptor(
            "defaultPropertyIndex",
            class$com$adventnet$idioms$treetablenavigator$TreeTableNavigatorBeanInfo == null
               ? (
                  class$com$adventnet$idioms$treetablenavigator$TreeTableNavigatorBeanInfo = class$(
                     "com.adventnet.idioms.treetablenavigator.TreeTableNavigatorBeanInfo"
                  )
               )
               : class$com$adventnet$idioms$treetablenavigator$TreeTableNavigatorBeanInfo,
            "getDefaultPropertyIndex",
            null
         );
         var0[3] = new PropertyDescriptor(
            "eventSetDescriptors",
            class$com$adventnet$idioms$treetablenavigator$TreeTableNavigatorBeanInfo == null
               ? (
                  class$com$adventnet$idioms$treetablenavigator$TreeTableNavigatorBeanInfo = class$(
                     "com.adventnet.idioms.treetablenavigator.TreeTableNavigatorBeanInfo"
                  )
               )
               : class$com$adventnet$idioms$treetablenavigator$TreeTableNavigatorBeanInfo,
            "getEventSetDescriptors",
            null
         );
         var0[4] = new PropertyDescriptor(
            "defaultEventIndex",
            class$com$adventnet$idioms$treetablenavigator$TreeTableNavigatorBeanInfo == null
               ? (
                  class$com$adventnet$idioms$treetablenavigator$TreeTableNavigatorBeanInfo = class$(
                     "com.adventnet.idioms.treetablenavigator.TreeTableNavigatorBeanInfo"
                  )
               )
               : class$com$adventnet$idioms$treetablenavigator$TreeTableNavigatorBeanInfo,
            "getDefaultEventIndex",
            null
         );
         var0[5] = new PropertyDescriptor(
            "additionalBeanInfo",
            class$com$adventnet$idioms$treetablenavigator$TreeTableNavigatorBeanInfo == null
               ? (
                  class$com$adventnet$idioms$treetablenavigator$TreeTableNavigatorBeanInfo = class$(
                     "com.adventnet.idioms.treetablenavigator.TreeTableNavigatorBeanInfo"
                  )
               )
               : class$com$adventnet$idioms$treetablenavigator$TreeTableNavigatorBeanInfo,
            "getAdditionalBeanInfo",
            null
         );
         var0[6] = new PropertyDescriptor(
            "methodDescriptors",
            class$com$adventnet$idioms$treetablenavigator$TreeTableNavigatorBeanInfo == null
               ? (
                  class$com$adventnet$idioms$treetablenavigator$TreeTableNavigatorBeanInfo = class$(
                     "com.adventnet.idioms.treetablenavigator.TreeTableNavigatorBeanInfo"
                  )
               )
               : class$com$adventnet$idioms$treetablenavigator$TreeTableNavigatorBeanInfo,
            "getMethodDescriptors",
            null
         );
         var0[7] = new IndexedPropertyDescriptor(
            "icon",
            class$com$adventnet$idioms$treetablenavigator$TreeTableNavigatorBeanInfo == null
               ? (
                  class$com$adventnet$idioms$treetablenavigator$TreeTableNavigatorBeanInfo = class$(
                     "com.adventnet.idioms.treetablenavigator.TreeTableNavigatorBeanInfo"
                  )
               )
               : class$com$adventnet$idioms$treetablenavigator$TreeTableNavigatorBeanInfo,
            null,
            null,
            "getIcon",
            null
         );
      } catch (IntrospectionException var2) {
      }

      return var0;
   }

   private static EventSetDescriptor[] getEdescriptor() {
      return new EventSetDescriptor[0];
   }

   private static MethodDescriptor[] getMdescriptor() {
      MethodDescriptor[] var0 = new MethodDescriptor[1];

      try {
         var0[0] = new MethodDescriptor(
            (class$com$adventnet$idioms$treetablenavigator$TreeTableNavigatorBeanInfo == null
                  ? (
                     class$com$adventnet$idioms$treetablenavigator$TreeTableNavigatorBeanInfo = class$(
                        "com.adventnet.idioms.treetablenavigator.TreeTableNavigatorBeanInfo"
                     )
                  )
                  : class$com$adventnet$idioms$treetablenavigator$TreeTableNavigatorBeanInfo)
               .getMethod("loadImage", class$java$lang$String == null ? (class$java$lang$String = class$("java.lang.String")) : class$java$lang$String)
         );
         var0[0].setDisplayName("");
      } catch (Exception var2) {
      }

      return var0;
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
