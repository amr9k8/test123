package com.adventnet.idioms.adventnetjcalendar;

import com.toedter.calendar.JCalendar;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.Point;
import java.awt.Toolkit;
import java.awt.Window;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.FocusEvent;
import java.awt.event.FocusListener;
import java.awt.event.MouseEvent;
import java.awt.event.MouseListener;
import java.beans.PropertyChangeEvent;
import java.beans.PropertyChangeListener;
import java.text.DateFormat;
import java.util.Calendar;
import java.util.Date;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.JPanel;
import javax.swing.JTextField;
import javax.swing.JWindow;
import javax.swing.border.SoftBevelBorder;
import javax.swing.event.AncestorEvent;
import javax.swing.event.AncestorListener;

public class AdventNetJCalendar extends JPanel implements ActionListener, PropertyChangeListener, MouseListener, AncestorListener, FocusListener {
   private JWindow calendarWindow;
   private JCalendar jCalendar;
   private Calendar calendar;
   private DateFormat df;
   private JButton calendarViewBtn;
   private JTextField dateField;
   private JPanel mainPanel;

   public AdventNetJCalendar() {
      this.initComponents();
      this.dateField.addAncestorListener(this);
      this.dateField.addFocusListener(this);
      this.df = DateFormat.getDateInstance(1);
      Date var1 = new Date();
      this.calendar = Calendar.getInstance();
      this.calendar.setTime(var1);
      this.jCalendar = new JCalendar();
      this.jCalendar.setBorder(new SoftBevelBorder(0));
      this.jCalendar.setCalendar(this.calendar);
      this.calendarViewBtn.addActionListener(this);
      this.jCalendar.addPropertyChangeListener(this);
      this.jCalendar.getDayChooser().addPropertyChangeListener(this);
      this.dateField.setText(this.df.format(var1));
   }

   private void initComponents() {
      this.mainPanel = new JPanel();
      this.calendarViewBtn = new JButton();
      this.dateField = new JTextField();
      this.setLayout(new BorderLayout());
      this.setName("");
      this.mainPanel.setLayout(new GridBagLayout());
      this.calendarViewBtn.setText("v");
      this.calendarViewBtn.setActionCommand("show");
      this.calendarViewBtn.setHorizontalTextPosition(2);
      this.calendarViewBtn.setMargin(new Insets(0, 0, 0, 0));
      this.calendarViewBtn.setMinimumSize(new Dimension(20, 20));
      this.calendarViewBtn.setPreferredSize(new Dimension(20, 20));
      GridBagConstraints var1 = new GridBagConstraints();
      var1.gridx = 1;
      var1.gridy = 0;
      var1.fill = 3;
      var1.anchor = 13;
      this.mainPanel.add(this.calendarViewBtn, var1);
      this.dateField.setEditable(false);
      this.dateField.setMinimumSize(new Dimension(100, 20));
      this.dateField.setPreferredSize(new Dimension(120, 20));
      this.dateField.addActionListener(new AdventNetJCalendar$1(this));
      var1 = new GridBagConstraints();
      var1.gridx = 0;
      var1.gridy = 0;
      var1.fill = 1;
      var1.weightx = 0.1;
      var1.weighty = 0.1;
      this.mainPanel.add(this.dateField, var1);
      this.add(this.mainPanel, "Center");
   }

   private void dateFieldActionPerformed(ActionEvent var1) {
   }

   private void initCalendarWindow(Window var1) {
      if (var1 != null) {
         var1.addMouseListener(this);
      }

      this.calendarWindow = new JWindow(var1);
      this.calendarWindow.addMouseListener(this);
      this.calendarWindow.getContentPane().add(this.jCalendar, "Center");
   }

   public void actionPerformed(ActionEvent var1) {
      String var2 = var1.getActionCommand();
      if (var2.equals("show")) {
         if (this.calendarWindow.isVisible()) {
            this.setCalendarVisible(false);
         } else {
            this.setCalendarVisible(true);
         }
      }
   }

   private Point getDisplayLocation(Component var1, Component var2) {
      Point var3 = var1.getLocationOnScreen();
      Dimension var4 = var2.getSize();
      int var5 = (int)var3.getX();
      int var6 = (int)var3.getY() + var1.getHeight();
      Dimension var7 = Toolkit.getDefaultToolkit().getScreenSize();
      if (var5 + var4.getWidth() > var7.getWidth()) {
         var5 -= (int)var4.getWidth();
      }

      if (var6 + var4.getHeight() > var7.getHeight()) {
         var6 = var6 - (int)var4.getHeight() - (int)var1.getSize().getHeight();
      }

      return new Point(var5, var6);
   }

   public void propertyChange(PropertyChangeEvent var1) {
      String var2 = var1.getPropertyName();
      if (var2.equals("calendar")) {
         this.calendar = (Calendar)var1.getNewValue();
         Date var3 = this.calendar.getTime();
         this.dateField.setText(this.df.format(var3));
      } else if (var2.equals("day")) {
         this.setCalendarVisible(false);
      }
   }

   public void mouseClicked(MouseEvent var1) {
   }

   public void mouseEntered(MouseEvent var1) {
   }

   public void mouseExited(MouseEvent var1) {
   }

   public void mousePressed(MouseEvent var1) {
      this.setCalendarVisible(false);
   }

   public void mouseReleased(MouseEvent var1) {
   }

   public void ancestorAdded(AncestorEvent var1) {
      JComponent var2 = var1.getComponent();
      Window var3 = this.getParentWindow(var2);
      this.initCalendarWindow(var3);
   }

   public void ancestorMoved(AncestorEvent var1) {
   }

   public void ancestorRemoved(AncestorEvent var1) {
   }

   public void focusGained(FocusEvent var1) {
      this.setCalendarVisible(false);
   }

   public void focusLost(FocusEvent var1) {
   }

   private Window getParentWindow(Component var1) {
      Container var2 = var1.getParent();
      if (var2 == null) {
         return null;
      } else {
         return var2 instanceof Window ? (Window)var2 : this.getParentWindow(var2);
      }
   }

   private void setCalendarVisible(boolean var1) {
      if (var1) {
         this.calendarWindow.pack();
         Point var2 = this.getDisplayLocation(this.calendarViewBtn, this.calendarWindow);
         this.calendarWindow.setLocation(var2);
         this.calendarWindow.setVisible(true);
      } else {
         this.calendarWindow.setVisible(false);
      }
   }

   public static void main(String[] var0) {
      JFrame var1 = new JFrame();
      AdventNetJCalendar var2 = new AdventNetJCalendar();
      JPanel var3 = new JPanel(new BorderLayout());
      var3.add(var2, "North");
      var1.getContentPane().add(var3, "North");
      var1.pack();
      var1.setVisible(true);
   }

   public Calendar getCalendar() {
      return this.calendar;
   }

   public void setCalendar(Calendar var1) {
      this.calendar = var1;
      if (this.jCalendar != null) {
         this.jCalendar.setCalendar(this.calendar);
         Date var2 = this.calendar.getTime();
         this.dateField.setText(this.df.format(var2));
      }
   }

   public void setEnabled(boolean var1) {
      super.setEnabled(var1);
      this.dateField.setEnabled(var1);
      this.calendarViewBtn.setEnabled(var1);
   }

   // $VF: synthetic method
   static void access$000(AdventNetJCalendar var0, ActionEvent var1) {
      var0.dateFieldActionPerformed(var1);
   }
}
