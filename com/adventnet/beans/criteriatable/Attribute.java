package com.adventnet.beans.criteriatable;

public class Attribute {
   public static final Class STRING_TYPE = Attribute.class$java$lang$String == null
      ? (Attribute.class$java$lang$String = class$("java.lang.String"))
      : Attribute.class$java$lang$String;
   public static final Class INTEGER_TYPE = Attribute.class$java$lang$Integer == null
      ? (Attribute.class$java$lang$Integer = class$("java.lang.Integer"))
      : Attribute.class$java$lang$Integer;
   public static final Class FLOAT_TYPE = Attribute.class$java$lang$Float == null
      ? (Attribute.class$java$lang$Float = class$("java.lang.Float"))
      : Attribute.class$java$lang$Float;
   public static final Class DOUBLE_TYPE = Attribute.class$java$lang$Double == null
      ? (Attribute.class$java$lang$Double = class$("java.lang.Double"))
      : Attribute.class$java$lang$Double;
   public static final Class LONG_TYPE = Attribute.class$java$lang$Long == null
      ? (Attribute.class$java$lang$Long = class$("java.lang.Long"))
      : Attribute.class$java$lang$Long;
   public static final Class DATE_TYPE = Attribute.class$java$util$Date == null
      ? (Attribute.class$java$util$Date = class$("java.util.Date"))
      : Attribute.class$java$util$Date;
   public static final Class BOOLEAN_TYPE = Attribute.class$java$lang$Boolean == null
      ? (Attribute.class$java$lang$Boolean = class$("java.lang.Boolean"))
      : Attribute.class$java$lang$Boolean;
   public static final Class OBJECT_TYPE = Attribute.class$java$lang$Object == null
      ? (Attribute.class$java$lang$Object = class$("java.lang.Object"))
      : Attribute.class$java$lang$Object;
   protected String displayName;
   protected Object valueObject;
   protected String[] comparators;
   protected AttributeValueEditorComponent valueEditor;
   protected Class type = OBJECT_TYPE;
   // $VF: synthetic field
   static Class class$java$lang$String;
   // $VF: synthetic field
   static Class class$java$lang$Integer;
   // $VF: synthetic field
   static Class class$java$lang$Float;
   // $VF: synthetic field
   static Class class$java$lang$Double;
   // $VF: synthetic field
   static Class class$java$lang$Long;
   // $VF: synthetic field
   static Class class$java$util$Date;
   // $VF: synthetic field
   static Class class$java$lang$Boolean;
   // $VF: synthetic field
   static Class class$java$lang$Object;

   public Attribute(String var1, Object var2, Class var3, String[] var4, AttributeValueEditorComponent var5) {
      this.displayName = var1;
      this.valueObject = var2;
      this.comparators = var4;
      this.valueEditor = var5;
      this.type = var3;
   }

   public Attribute(String var1, Object var2, String[] var3, AttributeValueEditorComponent var4) {
      this(var1, var2, STRING_TYPE, var3, var4);
   }

   public Attribute(String var1, Object var2, Class var3) {
      this(var1, var2, var3, null, null);
   }

   public Attribute(String var1, Object var2, Class var3, String[] var4) {
      this(var1, var2, var3, var4, null);
   }

   public Attribute(String var1, Object var2, Class var3, AttributeValueEditorComponent var4) {
      this(var1, var2, var3, null, var4);
   }

   public Class getAttributeClass() {
      return this.type;
   }

   public Object getValueObject() {
      return this.valueObject;
   }

   public String[] getComparators() {
      return this.comparators;
   }

   public AttributeValueEditorComponent getValueEditorComponent() {
      return this.valueEditor;
   }

   public String toString() {
      return this.displayName;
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
