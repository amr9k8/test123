package com.adventnet.tools.prevalent;

import java.applet.Applet;
import java.awt.BorderLayout;
import java.awt.Window;
import java.lang.reflect.Constructor;
import java.util.Enumeration;
import java.util.Hashtable;
import javax.swing.JPanel;

public class CardPanel extends JPanel {
   private Hashtable instances = new Hashtable(17);
   private String[] classNames = new String[0];
   private String[] cardNames = new String[0];
   private Applet applet;
   private String curCardName = null;

   public CardPanel() {
      this.setLayout(new BorderLayout());
   }

   public CardPanel(Applet appletArg) {
      this();
      this.applet = appletArg;
   }

   public String[] getClassNames() {
      return this.classNames;
   }

   public String[] getCardNames() {
      return this.cardNames;
   }

   private void clear() {
      this.showCard(null);
      Enumeration enumer = this.instances.elements();

      while (enumer.hasMoreElements()) {
         Object obj = enumer.nextElement();
         if (obj instanceof CardInterface) {
            ((CardInterface)obj).destroy();
         }
      }

      this.instances.clear();
   }

   public void setCardAndClassNames(String[] cardAndClassNamesArg) {
      this.clear();
      if (cardAndClassNamesArg == null) {
         this.classNames = new String[0];
         this.cardNames = new String[0];
      } else {
         this.cardNames = new String[cardAndClassNamesArg.length];
         this.classNames = new String[cardAndClassNamesArg.length];

         for (int i = 0; i < cardAndClassNamesArg.length; i++) {
            if (cardAndClassNamesArg[i] != null && !cardAndClassNamesArg[i].equals("")) {
               int seperator = cardAndClassNamesArg[i].indexOf(61);
               if (seperator == -1) {
                  throw new IllegalArgumentException(" the Class name is missing for card Name:" + cardAndClassNamesArg[i]);
               }

               String cardName = cardAndClassNamesArg[i].substring(0, seperator);
               this.cardNames[i] = cardName.trim();
               String className = cardAndClassNamesArg[i].substring(seperator + 1);
               this.classNames[i] = className.trim();
            }
         }
      }
   }

   public String[] getCardAndClassNames() {
      String[] cardAndClasNames = new String[this.cardNames.length];

      for (int i = 0; i < this.cardNames.length; i++) {
         cardAndClasNames[i] = this.cardNames[i] + "=" + this.classNames[i];
      }

      return cardAndClasNames;
   }

   public String getSelectedCardName() {
      return this.curCardName;
   }

   public java.awt.Component getSelectedCard() {
      return this.curCardName == null ? null : (java.awt.Component)this.instances.get(this.curCardName);
   }

   public java.awt.Component getCard(String cardNameArg) {
      return this.getCard(cardNameArg, null);
   }

   public java.awt.Component getCard(String cardNameArg, Object[] initParamsArg) {
      return this.getComponent(cardNameArg, initParamsArg);
   }

   public java.awt.Component getCardIfAlreadyCreated(String cardNameArg) {
      return (java.awt.Component)this.instances.get(cardNameArg);
   }

   public void showCard(String cardNameArg) {
      this.showCard(cardNameArg, null, null);
   }

   public void showCard(String cardNameArg, Object[] showParamsArg) {
      this.showCard(cardNameArg, showParamsArg, null);
   }

   public void showCard(String cardNameArg, Object[] showParamsArg, Object[] initParamsArg) {
      if (cardNameArg != this.curCardName && (cardNameArg == null || !cardNameArg.equals(this.curCardName))) {
         if (this.curCardName != null) {
            java.awt.Component comp = this.getComponent(0);
            if (comp instanceof CardInterface) {
               ((CardInterface)comp).disappear();
            }

            this.remove(comp);
            this.curCardName = null;
         }

         if (cardNameArg != null) {
            java.awt.Component comp = this.getComponent(cardNameArg, initParamsArg);
            this.add(comp, "Center");
            if (comp instanceof CardInterface) {
               ((CardInterface)comp).show(showParamsArg);
            }
         }

         this.curCardName = cardNameArg;
         this.revalidate();
         this.repaint();
      }
   }

   public String getFirstCardName() {
      return this.cardNames.length == 0 ? null : this.cardNames[0];
   }

   public String getNextCardName() {
      String nextCardName = null;
      if (this.curCardName == null) {
         if (this.cardNames.length > 0) {
            nextCardName = this.cardNames[0];
         }
      } else {
         int index = this.getIndexFor(this.curCardName);
         if (index != this.cardNames.length - 1) {
            nextCardName = this.cardNames[index + 1];
         }
      }

      return nextCardName;
   }

   public String getPreviousCardName() {
      String previousCardName = null;
      if (this.curCardName != null) {
         int index = this.getIndexFor(this.curCardName);
         if (index != 0) {
            previousCardName = this.cardNames[index - 1];
         }
      }

      return previousCardName;
   }

   private int getIndexFor(String cardNameArg) {
      int index = -1;

      for (int i = 0; i < this.cardNames.length; i++) {
         if (cardNameArg.equals(this.cardNames[i])) {
            index = i;
            break;
         }
      }

      return index;
   }

   private java.awt.Component getComponent(String cardNameArg, Object[] initParamsArg) {
      java.awt.Component comp = (java.awt.Component)this.instances.get(cardNameArg);
      if (comp != null) {
         return comp;
      } else {
         int index = this.getIndexFor(cardNameArg);
         if (index == -1) {
            throw new IllegalArgumentException(" CardName \"" + cardNameArg + "\" has not been specified in the CardAndClassNames property.");
         } else {
            comp = this.getCardComponent(this.classNames[index], cardNameArg);
            if (initParamsArg != null && comp instanceof CardInterface) {
               ((CardInterface)comp).initialize(initParamsArg);
            }

            this.instances.put(cardNameArg, comp);
            return comp;
         }
      }
   }

   private java.awt.Component getCardComponent(String classNameArg, String cardNameArg) {
      Class cls = null;

      try {
         cls = Class.forName(classNameArg);
      } catch (Throwable var8) {
         throw new NoClassDefFoundError(
            " Unable to create class \""
               + classNameArg
               + "\" corresponding to card \""
               + cardNameArg
               + "\". Encountered exception "
               + var8.getClass().getName()
               + ". Exception Message : "
               + var8.getMessage()
         );
      }

      if (!java.awt.Component.class.isAssignableFrom(cls)) {
         throw new IllegalArgumentException(
            " Cannot use class \""
               + classNameArg
               + "\" corresponding to card \""
               + cardNameArg
               + "\". The class is not a subclass of "
               + java.awt.Component.class.getName()
         );
      } else if (Window.class.isAssignableFrom(cls)) {
         throw new IllegalArgumentException(
            " Cannot use class \""
               + classNameArg
               + "\" corresponding to card \""
               + cardNameArg
               + "\". The class is a subclass of "
               + Window.class.getName()
               + ".Cannot add a window to a container"
         );
      } else {
         Object obj = null;

         try {
            if (this.applet != null) {
               try {
                  Constructor cons = cls.getConstructor(Applet.class);
                  obj = cons.newInstance(this.applet);
               } catch (NoSuchMethodException var7) {
               }
            }

            if (obj == null) {
               obj = cls.newInstance();
            }
         } catch (Throwable var9) {
            throw new InstantiationError(
               " Unable to create a new Instance of class \""
                  + classNameArg
                  + "\" corresponding to card \""
                  + cardNameArg
                  + "\". Encountered exception "
                  + var9.getClass().getName()
                  + ". Exception Message : "
                  + var9.getMessage()
            );
         }

         return (java.awt.Component)obj;
      }
   }
}
