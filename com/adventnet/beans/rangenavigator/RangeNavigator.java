package com.adventnet.beans.rangenavigator;

import com.adventnet.beans.rangenavigator.events.ActionComboEvent;
import com.adventnet.beans.rangenavigator.events.ActionComboListener;
import com.adventnet.beans.rangenavigator.events.NavigationEvent;
import com.adventnet.beans.rangenavigator.events.NavigationListener;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.FocusEvent;
import java.awt.event.FocusListener;
import java.awt.event.KeyEvent;
import java.awt.event.KeyListener;
import java.beans.PropertyChangeSupport;
import java.io.Serializable;
import java.util.ArrayList;
import java.util.EventListener;
import java.util.Hashtable;
import java.util.MissingResourceException;
import java.util.ResourceBundle;
import java.util.Vector;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextField;
import javax.swing.JToggleButton;
import javax.swing.JToolBar;
import javax.swing.text.JTextComponent;

public class RangeNavigator extends JToolBar implements NavigationListener, ActionListener, FocusListener, KeyListener, Serializable {
   public static final int LEFT = 0;
   public static final int CENTER = 1;
   public static final int RIGHT = 2;
   private int align = 0;
   private LabeledNumericTextField totalPanel;
   private RangePanel fromtoPanel;
   private RangePanel pagePanel;
   private PageLengthPanel pageLengthPanel;
   private NavigationButtonsPanel buttonPanel;
   private ActionComboPanel actionPanel;
   private static ResourceBundle bundle;
   private JPanel[] panelArray;
   private NumericTextField numericTextField = null;
   private NavigationModel dataModel = null;
   private Vector actionVector = null;
   private Hashtable actionComboItems = null;
   private PropertyChangeSupport propertySupport;
   private long[] comboArr = new long[]{10L, 25L, 50L, 100L};
   private long lastEnteredPageLen;
   private boolean acceptAllPageLengths = false;
   // $VF: synthetic field
   static Class class$java$awt$event$ActionListener;

   public RangeNavigator() {
      this.init();
   }

   private void init() {
      this.totalPanel = new LabeledNumericTextField("Total", 0L, 5);
      this.fromtoPanel = new RangePanel("From", 0L, "To", 0L, 5, 5);
      this.pagePanel = new RangePanel("Page", 0L, "of", 0L, 5, 5);
      this.pageLengthPanel = new PageLengthPanel();
      this.buttonPanel = new NavigationButtonsPanel();
      this.actionPanel = new ActionComboPanel();
      this.panelArray = new JPanel[6];
      this.actionVector = new Vector();
      this.setTotalFieldEditable(false);
      this.setPageLengthComboEditable(true);
      this.setTotalPagesEditable(false);
      this.setRangeNavigatorUI();
      this.setPageLengths(this.comboArr);
      this.setModel(this.createDefaultDataModel());
      this.getFromField().addActionListener(this);
      this.getFromField().addFocusListener(this);
      this.getFromField().addKeyListener(this);
      this.getToField().addActionListener(this);
      this.getToField().addFocusListener(this);
      this.getToField().addKeyListener(this);
      this.getPageField().addFocusListener(this);
      this.getPageField().addActionListener(this);
      this.getPageField().addKeyListener(this);
      this.getActionCombo().addActionListener(this);
      this.getPageLengthTextField().addFocusListener(this);
      this.getPageLengthTextField().addKeyListener(this);
      this.getFirstButton().addActionListener(this);
      this.getPreviousButton().addActionListener(this);
      this.getNextButton().addActionListener(this);
      this.getLastButton().addActionListener(this);
      this.getPageLengthCombo().addActionListener(this);
      this.getActionPanel().setVisible(false);
      ResourceBundle var1 = ResourceBundle.getBundle("com/adventnet/beans/rangenavigator/RangeNavigator");
      this.setResourceBundle(var1);
      super.setFloatable(false);
   }

   public void setModel(NavigationModel var1) {
      if (var1 == null) {
         new IllegalArgumentException("Cannot set null model to RangeNavigator");
      }

      if (this.dataModel != var1) {
         this.dataModel = var1;
         var1.addNavigationListener(this);
         this.navigationChanged(new NavigationEvent(var1));
      }
   }

   protected NavigationModel createDefaultDataModel() {
      return new DefaultNavigationModel(100L);
   }

   public NavigationModel getModel() {
      return this.dataModel;
   }

   public LabeledNumericTextField getTotalPanel() {
      return this.totalPanel;
   }

   public RangePanel getFromToPanel() {
      return this.fromtoPanel;
   }

   public RangePanel getPagePanel() {
      return this.pagePanel;
   }

   public PageLengthPanel getPageLengthPanel() {
      return this.pageLengthPanel;
   }

   public NavigationButtonsPanel getButtonPanel() {
      return this.buttonPanel;
   }

   public ActionComboPanel getActionPanel() {
      return this.actionPanel;
   }

   private void intializeRNPanels() {
      this.panelArray[0] = this.totalPanel;
      this.panelArray[0].setMinimumSize(this.panelArray[0].getPreferredSize());
      this.panelArray[1] = this.fromtoPanel;
      this.panelArray[1].setMinimumSize(this.panelArray[1].getPreferredSize());
      this.panelArray[2] = this.pagePanel;
      this.panelArray[2].setMinimumSize(this.panelArray[2].getPreferredSize());
      this.panelArray[3] = this.pageLengthPanel;
      this.panelArray[3].setMinimumSize(this.panelArray[3].getPreferredSize());
      this.panelArray[4] = this.buttonPanel;
      this.panelArray[4].setMinimumSize(this.panelArray[4].getPreferredSize());
      this.panelArray[5] = this.actionPanel;
      this.panelArray[5].setMinimumSize(this.panelArray[5].getPreferredSize());
   }

   protected void setRangeNavigatorUI() {
      this.intializeRNPanels();
      boolean var1 = false;

      for (int var2 = 0; var2 < 6; var2++) {
         this.add(this.panelArray[var2]);
      }

      this.updateUI();
   }

   public JTextField getFromField() {
      return this.fromtoPanel.getFirstComponent().getField();
   }

   public JTextField getToField() {
      return this.fromtoPanel.getSecondComponent().getField();
   }

   public JTextField getPageField() {
      JTextField var1 = this.pagePanel.getFirstComponent().getField();
      var1.setDocument(new NumericTextField("0123456789-"));
      var1.setCaretPosition(0);
      return var1;
   }

   private void setTotalFieldEditable(boolean var1) {
      this.totalPanel.getField().setEditable(var1);
   }

   public void setPageLengthComboEditable(boolean var1) {
      this.pageLengthPanel.getPageLengthCombo().setEditable(var1);
   }

   private void setTotalPagesEditable(boolean var1) {
      this.pagePanel.getSecondComponent().getField().setEditable(var1);
   }

   public void setPageLengths(long[] var1) {
      this.comboArr = var1;
      this.getPageLengthCombo().removeAllItems();

      for (int var2 = 0; var2 < var1.length; var2++) {
         Long var3 = new Long(var1[var2]);
         this.getPageLengthCombo().addItem(var3);
      }
   }

   public long[] getPageLengths() {
      return this.comboArr;
   }

   public long[] getPageLengthComboValues() {
      long[] var1 = new long[this.getPageLengthCombo().getItemCount()];

      for (int var2 = 0; var2 < this.getPageLengthCombo().getItemCount(); var2++) {
         Long var3 = (Long)this.getPageLengthCombo().getItemAt(var2);
         var1[var2] = var3;
      }

      return var1;
   }

   private JTextField getPageLengthTextField() {
      return (JTextField)this.pageLengthPanel.getPageLengthCombo().getEditor().getEditorComponent();
   }

   public JComboBox getPageLengthCombo() {
      return this.pageLengthPanel.getPageLengthCombo();
   }

   private void setFirstButtonToolTip(String var1) {
      if (var1 != null) {
         if (!"".equals(var1)) {
            this.buttonPanel.getFirstButton().setToolTipText(var1);
         } else {
            this.buttonPanel.getFirstButton().setToolTipText("First");
         }
      } else {
         this.buttonPanel.getFirstButton().setToolTipText("First");
      }
   }

   private void setPreviousButtonToolTip(String var1) {
      if (var1 != null) {
         if (!"".equals(var1)) {
            this.buttonPanel.getPreviousButton().setToolTipText(var1);
         } else {
            this.buttonPanel.getPreviousButton().setToolTipText("Previous");
         }
      } else {
         this.buttonPanel.getPreviousButton().setToolTipText("Previous");
      }
   }

   private void setNextButtonToolTip(String var1) {
      if (var1 != null) {
         if (!"".equals(var1)) {
            this.buttonPanel.getNextButton().setToolTipText(var1);
         } else {
            this.buttonPanel.getNextButton().setToolTipText("Next");
         }
      } else {
         this.buttonPanel.getNextButton().setToolTipText("Next");
      }
   }

   private void setLastButtonToolTip(String var1) {
      if (var1 != null) {
         if (!"".equals(var1)) {
            this.buttonPanel.getLastButton().setToolTipText(var1);
         } else {
            this.buttonPanel.getLastButton().setToolTipText("Last");
         }
      } else {
         this.buttonPanel.getLastButton().setToolTipText("Last");
      }
   }

   public JButton getFirstButton() {
      return this.buttonPanel.getFirstButton();
   }

   public JButton getPreviousButton() {
      return this.buttonPanel.getPreviousButton();
   }

   public JButton getNextButton() {
      return this.buttonPanel.getNextButton();
   }

   public JButton getLastButton() {
      return this.buttonPanel.getLastButton();
   }

   public JLabel getTotalLabel() {
      return this.totalPanel.getLabelComponent();
   }

   public JLabel getFromLabel() {
      return this.fromtoPanel.getFirstComponent().getLabelComponent();
   }

   public JLabel getToLabel() {
      return this.fromtoPanel.getSecondComponent().getLabelComponent();
   }

   public JLabel getPageLabel() {
      return this.pagePanel.getFirstComponent().getLabelComponent();
   }

   public JLabel getShowLabel() {
      return this.pageLengthPanel.getShowLabel();
   }

   public String getPerPageLabel() {
      return this.pageLengthPanel.getPerPageText();
   }

   public String getOfLabel() {
      return this.pagePanel.getSecondText();
   }

   public JLabel getActionLabel() {
      return this.actionPanel.getActionLabelComponent();
   }

   public void setTotalLabel(String var1) {
      if (var1 != null && !var1.trim().equals("")) {
         this.totalPanel.setLabel(var1);
      } else {
         this.totalPanel.setLabel(getString("Total"));
      }
   }

   public void setFromLabel(String var1) {
      if (var1 != null && !var1.trim().equals("")) {
         this.fromtoPanel.setFirstText(var1);
      } else {
         this.fromtoPanel.setFirstText(getString("From"));
      }
   }

   public void setFromLabel(String var1, char var2) {
      if (var1 != null && !var1.trim().equals("")) {
         this.fromtoPanel.setFirstText(var1);
      } else {
         this.fromtoPanel.setFirstText(getString("From"));
      }

      this.getFromLabel().setDisplayedMnemonic(var2);
      this.getFromLabel().setLabelFor(this.getFromField());
   }

   public void setToLabel(String var1) {
      if (var1 != null && !var1.trim().equals("")) {
         this.fromtoPanel.setSecondText(var1);
      } else {
         this.fromtoPanel.setSecondText(getString("To"));
      }
   }

   public void setToLabel(String var1, char var2) {
      if (var1 != null && !var1.trim().equals("")) {
         this.fromtoPanel.setSecondText(var1);
      } else {
         this.fromtoPanel.setSecondText(getString("To"));
      }

      this.getToLabel().setDisplayedMnemonic(var2);
      this.getToLabel().setLabelFor(this.getToField());
   }

   public void setPageLabel(String var1) {
      if (var1 != null && !var1.trim().equals("")) {
         this.pagePanel.setFirstText(var1);
      } else {
         this.pagePanel.setFirstText(getString("Page"));
      }
   }

   public void setPageLabel(String var1, char var2) {
      if (var1 != null && !var1.trim().equals("")) {
         this.pagePanel.setFirstText(var1);
      } else {
         this.pagePanel.setFirstText(getString("Page"));
      }

      this.getPageLabel().setDisplayedMnemonic(var2);
      this.getPageLabel().setLabelFor(this.getPageField());
   }

   public void setShowLabel(String var1) {
      if (var1 != null && !var1.trim().equals("")) {
         this.pageLengthPanel.setPageLengthText(var1);
      } else {
         this.pageLengthPanel.setPageLengthText(getString("Show"));
      }
   }

   public void setShowLabel(String var1, char var2) {
      if (var1 != null && !var1.trim().equals("")) {
         this.pageLengthPanel.setPageLengthText(var1);
      } else {
         this.pageLengthPanel.setPageLengthText(getString("Show"));
      }

      this.getShowLabel().setDisplayedMnemonic(var2);
      this.getShowLabel().setLabelFor(this.getPageLengthCombo());
   }

   public void setPerPageLabel(String var1) {
      if (var1 != null && !var1.trim().equals("")) {
         this.pageLengthPanel.setPerPageText(var1);
      } else {
         this.pageLengthPanel.setPerPageText(getString("per page"));
      }
   }

   public void setOfLabel(String var1) {
      if (var1 != null && !var1.trim().equals("")) {
         this.pagePanel.setSecondText(var1);
      } else {
         this.pagePanel.setSecondText(getString("of"));
      }
   }

   public void setActionLabel(String var1) {
      if (var1 != null && !var1.trim().equals("")) {
         this.actionPanel.setActionLabel(var1);
      } else {
         this.actionPanel.setActionLabel(getString("Action"));
      }
   }

   public void setActionLabel(String var1, char var2) {
      if (var1 != null && !var1.trim().equals("")) {
         this.actionPanel.setActionLabel(var1);
      } else {
         this.actionPanel.setActionLabel(getString("Action"));
      }

      this.getActionLabel().setDisplayedMnemonic(var2);
      this.getActionLabel().setLabelFor(this.getActionCombo());
   }

   public void addActionComboStringItems(String[] var1) {
      this.actionPanel.addActionComboStringItems(var1);
   }

   public void addActionComboButtonItem(JToggleButton var1) {
      this.actionPanel.addActionComboButtonItems(var1);
   }

   public JComboBox getActionCombo() {
      return this.actionPanel.getActionCombo();
   }

   public void addActionComboListener(ActionComboListener var1) {
      this.actionVector.add(var1);
   }

   public void removeActionComboListener(ActionComboListener var1) {
      this.actionVector.remove(var1);
   }

   public void setResourceBundle(ResourceBundle var1) {
      bundle = var1;
      this.setUpProperties();
   }

   public ResourceBundle getResourceBundle() {
      return bundle;
   }

   public static String getString(String var0) {
      String var1 = null;
      if (bundle != null) {
         try {
            var1 = bundle.getString(var0);
         } catch (MissingResourceException var3) {
         }
      }

      return var1 != null && !var1.equals("") ? var1 : var0.trim();
   }

   private void setUpProperties() {
      this.setTotalLabel(getString("Total"));
      this.setFromLabel(getString("From"), 'm');
      this.setToLabel(getString("To"), 't');
      this.setPageLabel(getString("Page"), 'g');
      this.setShowLabel(getString("Show"), 's');
      this.setPerPageLabel(getString("per page"));
      this.setOfLabel(getString("of"));
      this.setActionLabel(getString("Action"), 'a');
      this.setFirstButtonToolTip(getString("First"));
      this.getFirstButton().setMnemonic('f');
      this.setPreviousButtonToolTip(getString("Previous"));
      this.getNextButton().setMnemonic('n');
      this.setNextButtonToolTip(getString("Next"));
      this.getPreviousButton().setMnemonic('p');
      this.setLastButtonToolTip(getString("Last"));
      this.getLastButton().setMnemonic('l');
   }

   private void calculateTotalPagesAndCurrentPage() {
      long var1 = this.getModel().getStartIndex();
      long var3 = this.getModel().getEndIndex();
      long var5 = this.getModel().getPageLength();
      long var7 = this.getModel().getTotalRecordsCount();
      long var9 = var7 / var5;
      if (var7 % var5 != 0L) {
         var9++;
      }

      this.setTotalPages(var9);
      if (var9 == 0L) {
         this.setCurrentPage(0L);
      } else if (var5 == 1L) {
         this.setCurrentPage(var1);
      } else {
         long var11 = var1 / var5;
         long var13 = var3 / var5;
         long var15 = var11 * var5 + 1L + var5 - 1L;
         long var17 = Math.abs(var1 - var15);
         long var19 = Math.abs(var15 - var3);
         if (var19 > var17) {
            this.setCurrentPage(var13 + 1L);
         } else {
            this.setCurrentPage(var11 + 1L);
         }
      }
   }

   private void setCurrentPage(long var1) {
      this.getPagePanel().getFirstComponent().getField().setText(String.valueOf(var1));
   }

   private void setTotalPages(long var1) {
      this.getPagePanel().getSecondComponent().getField().setText(String.valueOf(var1));
   }

   public long getTotalPages() {
      String var1 = this.getPagePanel().getFirstComponent().getField().getText();
      return Long.parseLong(var1);
   }

   private void showPage(long var1) {
      long var3 = this.getModel().getPageLength();
      long var5 = (var1 - 1L) * var3 + 1L;
      long var7 = var5 + var3 - 1L;
      this.getModel().showRange(var5, var7);
   }

   public long getCurrentPage() {
      String var1 = this.getPagePanel().getFirstComponent().getField().getText();
      return Long.parseLong(var1);
   }

   public void setAcceptAllPageLengths(boolean var1) {
      this.acceptAllPageLengths = var1;
   }

   public boolean getAcceptAllPageLengths() {
      return this.acceptAllPageLengths;
   }

   private void displayPageLength(long var1) {
      EventListener[] var3 = this.getPageLengthCombo()
         .getListeners(
            class$java$awt$event$ActionListener == null
               ? (class$java$awt$event$ActionListener = class$("java.awt.event.ActionListener"))
               : class$java$awt$event$ActionListener
         );

      for (int var4 = 0; var4 < var3.length; var4++) {
         this.getPageLengthCombo().removeActionListener((ActionListener)var3[var4]);
      }

      Long var5 = new Long(var1);
      ArrayList var6 = new ArrayList();
      if (!this.acceptAllPageLengths) {
         this.getPageLengthCombo().removeAllItems();

         for (int var7 = 0; var7 < this.getPageLengths().length; var7++) {
            Long var8 = new Long(this.getPageLengths()[var7]);
            var6.add(var8);
            this.getPageLengthCombo().addItem(var8);
         }

         boolean var11 = false;
         if (!var6.contains(var5)) {
            var11 = true;
            var6.add(var5);
            this.lastEnteredPageLen = var1;
            this.getPageLengthCombo().addItem(var5);
         }

         if (!var11 && this.lastEnteredPageLen > 0L) {
            this.getPageLengthCombo().addItem(new Long(this.lastEnteredPageLen));
         }

         this.getPageLengthCombo().setSelectedItem(var5);
      } else {
         for (int var9 = 0; var9 < this.getPageLengthCombo().getItemCount(); var9++) {
            Long var12 = (Long)this.getPageLengthCombo().getItemAt(var9);
            var6.add(var12);
         }

         if (!var6.contains(var5)) {
            this.getPageLengthCombo().addItem(var5);
         }

         this.getPageLengthCombo().setSelectedItem(var5);
      }

      for (int var10 = 0; var10 < var3.length; var10++) {
         this.getPageLengthCombo().addActionListener((ActionListener)var3[var10]);
      }
   }

   public long getPageLength() {
      Object var1 = this.getPageLengthCombo().getSelectedItem();
      return Long.parseLong(var1.toString());
   }

   public void navigationChanged(NavigationEvent var1) {
      NavigationModel var2 = this.getModel();
      this.getTotalPanel().getField().setText(String.valueOf(var2.getTotalRecordsCount()));
      this.getFromToPanel().getFirstComponent().getField().setText(String.valueOf(var2.getStartIndex()));
      this.getFromToPanel().getSecondComponent().getField().setText(String.valueOf(var2.getEndIndex()));
      this.displayPageLength(var2.getPageLength());
      this.calculateTotalPagesAndCurrentPage();
      this.setButtonStates();
   }

   private void setButtonStates() {
      long var1 = this.getModel().getStartIndex();
      long var3 = this.getModel().getEndIndex();
      long var5 = this.getModel().getPageLength();
      long var7 = this.getModel().getTotalRecordsCount();
      this.getFirstButton().setEnabled(var1 != 1L && var1 != 0L);
      this.getLastButton().setEnabled(var3 != var7);
      this.getPreviousButton().setEnabled(var1 != 1L && var1 != 0L);
      this.getNextButton().setEnabled(var3 != var7);
   }

   public void actionPerformed(ActionEvent var1) {
      long var2 = this.getModel().getStartIndex();
      long var4 = this.getModel().getEndIndex();
      long var6 = this.getModel().getPageLength();
      long var8 = this.getModel().getTotalRecordsCount();
      if (var1.getSource() == this.getFirstButton()) {
         this.getModel().showRange(1L, 1L + var6 - 1L);
      } else if (var1.getSource() == this.getLastButton()) {
         var4 = this.getModel().getTotalRecordsCount();
         var2 = var4 - var6 + 1L < 0L ? 1L : var4 - var6 + 1L;
         this.getModel().showRange(var2, var4);
      } else if (var1.getSource() == this.getNextButton()) {
         var2 = this.getModel().getEndIndex() + 1L;
         var6 = this.getModel().getPageLength();
         var4 = var2 + var6 - 1L;
         if (var4 > this.getModel().getTotalRecordsCount()) {
            var4 = this.getModel().getTotalRecordsCount();
         }

         this.getModel().showRange(var2, var4);
      } else if (var1.getSource() == this.getPreviousButton()) {
         var4 = this.getModel().getStartIndex() - 1L;
         var6 = this.getModel().getPageLength();
         var2 = var4 - var6 + 1L;
         if (var2 <= 0L) {
            var2 = 1L;
         }

         if (var4 - var2 + 1L < var6) {
            var4 = var6;
         }

         this.getModel().showRange(var2, var4);
      } else if (var1.getSource() == this.getPageLengthCombo()) {
         try {
            var6 = Long.parseLong(this.getPageLengthCombo().getSelectedItem().toString());
         } catch (NumberFormatException var12) {
            this.navigationChanged(new NavigationEvent(this.dataModel));
            return;
         } catch (NullPointerException var13) {
            return;
         }

         if (var6 != 0L) {
            this.getModel().setPageLength(var6);
         } else {
            this.navigationChanged(new NavigationEvent(this.dataModel));
         }
      } else if (var1.getSource() != this.getFromToPanel().getFirstComponent().getField()
         && var1.getSource() != this.getFromToPanel().getSecondComponent().getField()) {
         if (var1.getSource() == this.getPagePanel().getFirstComponent().getField()) {
            try {
               long var28 = Long.parseLong(this.getPagePanel().getFirstComponent().getField().getText());
               this.showPage(var28);
            } catch (NumberFormatException var14) {
               this.navigationChanged(new NavigationEvent(this.dataModel));
            }
         }

         if (var1.getSource() == this.getActionCombo()) {
            Object var29 = this.getActionCombo().getSelectedItem();
            if (var29 != null) {
               this.fireActionComboEvent();
            }
         }
      } else {
         try {
            var2 = Long.parseLong(this.getFromToPanel().getFirstComponent().getField().getText());
            var4 = Long.parseLong(this.getFromToPanel().getSecondComponent().getField().getText());
         } catch (NumberFormatException var15) {
            this.navigationChanged(new NavigationEvent(this.dataModel));
            return;
         }

         long var10 = var4 - var2 + 1L;
         if (var10 != 0L && var2 > 0L && var4 > 0L) {
            var10 = var10 > this.getModel().getTotalRecordsCount() ? this.getModel().getTotalRecordsCount() : var10;
            this.getModel().setPageLength(var10);
         }

         this.getModel().showRange(var2, var4);
      }
   }

   private void fireActionComboEvent() {
      ActionComboEvent var1 = this.createActionEventObject();

      for (int var2 = 0; var2 < this.actionVector.size(); var2++) {
         ((ActionComboListener)this.actionVector.get(var2)).actionChangedEvent(var1);
      }
   }

   private ActionComboEvent createActionEventObject() {
      ActionComboEvent var1 = new ActionComboEvent(this);
      var1.totalValue = this.getModel().getTotalRecordsCount();
      var1.fromValue = this.getModel().getStartIndex();
      var1.toValue = this.getModel().getEndIndex();
      var1.pageNo = this.getCurrentPage();
      var1.totalPages = this.getTotalPages();
      var1.actionItem = this.actionPanel.getActionCombo().getSelectedItem();
      var1.pageLength = this.getModel().getPageLength();
      return var1;
   }

   public void focusLost(FocusEvent var1) {
      if (var1.getSource() != this.getFromToPanel().getFirstComponent().getField()) {
         if (var1.getSource() == this.getFromToPanel().getSecondComponent().getField()) {
            this.navigationChanged(new NavigationEvent(this.dataModel));
         } else {
            this.actionPerformed(new ActionEvent(var1.getSource(), var1.getID(), ""));
         }
      }
   }

   public void focusGained(FocusEvent var1) {
      Object var2 = var1.getSource();
      if (var2 != null && var2 instanceof JTextComponent) {
         ((JTextComponent)var2).selectAll();
      }
   }

   public void keyPressed(KeyEvent var1) {
   }

   public void keyReleased(KeyEvent var1) {
   }

   public void keyTyped(KeyEvent var1) {
      Object var2 = var1.getSource();
      if (var2 instanceof JTextComponent) {
         JTextComponent var3 = (JTextComponent)var2;
         int var4 = var3.getCaretPosition();
         if ((var4 == 0 || var3.getSelectedText() != null && var3.getSelectedText().length() == var4) && var1.getKeyChar() == '0') {
            var1.consume();
         }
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
