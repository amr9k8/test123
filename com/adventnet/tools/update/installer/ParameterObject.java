package com.adventnet.tools.update.installer;

import java.applet.Applet;
import java.util.Enumeration;
import java.util.Hashtable;
import java.util.Properties;
import javax.swing.event.EventListenerList;

public class ParameterObject {
   private Hashtable ht = new Hashtable();
   private EventListenerList listenerList = new EventListenerList();
   private static String usage = "";

   public ParameterObject() {
   }

   public ParameterObject(String[] params, String[] args) {
      createUsage(params);

      for (int i = 0; i < args.length; i += 2) {
         int index = args[i].indexOf("-");
         if (index == -1) {
            usage_error();
         }

         if (args[i].length() == 1) {
            usage_error();
         }

         String key = args[i].substring(index + 1);
         String value = args[i + 1];
         if (value == null) {
            usage_error();
         }

         this.ht.put(key, value);
      }

      for (int i = 0; i < params.length; i++) {
         if (!this.ht.containsKey(params[i])) {
            usage_error();
         }
      }
   }

   public ParameterObject(Properties props) {
      this.ht = props;
   }

   public void setParameters(Properties props) {
      if (props != null) {
         boolean changed = false;
         changed = this.checkIfDifferent(props);
         if (changed) {
            Enumeration enum1 = props.keys();

            while (enum1.hasMoreElements()) {
               Object key = enum1.nextElement();
               Object value = props.get((String)key);
               this.ht.put(key, value);
            }

            this.fireParameterChanged();
         }
      }
   }

   public boolean checkIfDifferent(Properties props) {
      boolean modified = false;
      Enumeration enum1 = props.keys();

      while (enum1.hasMoreElements()) {
         Object key = enum1.nextElement();
         Object value = props.get((String)key);
         if (!((String)value).equals((String)this.ht.get(key))) {
            modified = true;
            break;
         }
      }

      return modified;
   }

   public Object getParameter(Object input) {
      return this.ht.get(input);
   }

   public void initializeParameters(Applet app, String[] params) {
      createUsage(params);
      if (app != null) {
         for (int i = 0; i < params.length; i++) {
            this.ht.put(params[i], app.getParameter(params[i]));
         }

         this.fireParameterChanged();
      }
   }

   private static void createUsage(String[] param) {
      for (int i = 0; i < param.length; i++) {
         usage = usage + "-" + param[i] + " " + param[i].toLowerCase() + " ";
      }
   }

   static void usage_error() {
      ConsoleOut.println("Warning Message :Application needs certain parameters. ");
      ConsoleOut.println("Usage: " + usage);
   }

   public ParameterChangeListener[] getListenerList() {
      Object[] lList = this.listenerList.getListenerList();
      int n = this.listenerList.getListenerCount(ParameterChangeListener.class);
      ParameterChangeListener[] returnArray = new ParameterChangeListener[n];
      int temp = 0;

      for (int i = lList.length - 2; i >= 0; i -= 2) {
         if (lList[i] == ParameterChangeListener.class) {
            returnArray[temp++] = (ParameterChangeListener)lList[i + 1];
         }
      }

      return returnArray;
   }

   public void addParameterChangeListener(ParameterChangeListener pcl) {
      this.listenerList.add(ParameterChangeListener.class, pcl);
   }

   public void removeParameterChangeListener(ParameterChangeListener pcl) {
      this.listenerList.remove(ParameterChangeListener.class, pcl);
   }

   public void setParameter(Object key, Object value) {
      this.ht.put(key, value);
   }

   public void fireParameterChanged() {
      int size = this.listenerList.getListenerCount() * 2;
      Object[] obj = this.listenerList.getListenerList();

      for (int i = 1; i < size; i += 2) {
         ((ParameterChangeListener)obj[i]).parameterChanged(this);
      }
   }
}
