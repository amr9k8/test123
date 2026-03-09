package com.adventnet.beans.smartsearchcomponent;

import com.adventnet.beans.criteriatable.Criteria;
import com.adventnet.beans.morefewercomponent.MoreFewerComponent;
import com.adventnet.beans.smartsearchcomponent.events.SearchEvent;
import com.adventnet.beans.smartsearchcomponent.events.SearchListener;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.event.ActionEvent;
import java.util.EventListener;
import java.util.MissingResourceException;
import java.util.ResourceBundle;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JSplitPane;
import javax.swing.event.EventListenerList;

public class SmartSearchComponent extends JPanel {
   protected EventListenerList listenerList;
   protected ResourceBundle bundle;
   private Cursor busyCursor = new Cursor(3);
   private Cursor defaultCursor = new Cursor(0);
   private JPanel topPanel;
   private JPanel buttonsPanel;
   private JButton help;
   private JSplitPane jSplitPane1;
   private JLabel searchTargetText;
   private JPanel searchTargetPanel;
   private JButton search;
   private JButton stopSearch;
   private JComboBox searchTargetCombo;
   private MoreFewerComponent moreFewerComponent1;
   // $VF: synthetic field
   static Class class$com$adventnet$beans$smartsearchcomponent$events$SearchListener;

   public SmartSearchComponent() {
      this.initComponents();
      this.init();
   }

   private void init() {
      this.jSplitPane1.setBottomComponent(new JPanel());
      this.listenerList = new EventListenerList();
      this.setUpTexts();
      this.search.setEnabled(true);
      this.stopSearch.setEnabled(false);
   }

   private void initComponents() {
      this.topPanel = new JPanel();
      this.searchTargetPanel = new JPanel();
      this.searchTargetText = new JLabel();
      this.searchTargetCombo = new JComboBox();
      this.buttonsPanel = new JPanel();
      this.search = new JButton();
      this.stopSearch = new JButton();
      this.help = new JButton();
      this.jSplitPane1 = new JSplitPane();
      this.moreFewerComponent1 = new MoreFewerComponent();
      this.setLayout(new BorderLayout());
      this.topPanel.setLayout(new BorderLayout());
      this.searchTargetPanel.setLayout(new FlowLayout(0));
      this.searchTargetText.setText("Search Items in:");
      this.searchTargetPanel.add(this.searchTargetText);
      this.searchTargetPanel.add(this.searchTargetCombo);
      this.topPanel.add(this.searchTargetPanel, "Center");
      this.buttonsPanel.setLayout(new GridBagLayout());
      this.search.setText("Search");
      this.search.addActionListener(new SmartSearchComponent$1(this));
      GridBagConstraints var1 = new GridBagConstraints();
      var1.fill = 2;
      var1.anchor = 11;
      this.buttonsPanel.add(this.search, var1);
      this.stopSearch.setText("Stop Search");
      this.stopSearch.addActionListener(new SmartSearchComponent$2(this));
      var1 = new GridBagConstraints();
      var1.gridx = 0;
      var1.gridy = 1;
      var1.fill = 2;
      var1.anchor = 11;
      var1.insets = new Insets(5, 0, 5, 0);
      this.buttonsPanel.add(this.stopSearch, var1);
      this.help.setText("Help");
      var1 = new GridBagConstraints();
      var1.gridx = 0;
      var1.gridy = 2;
      var1.fill = 2;
      var1.anchor = 11;
      var1.insets = new Insets(0, 0, 5, 0);
      this.buttonsPanel.add(this.help, var1);
      this.topPanel.add(this.buttonsPanel, "East");
      this.add(this.topPanel, "North");
      this.jSplitPane1.setOrientation(0);
      this.jSplitPane1.setNextFocusableComponent(this.searchTargetText);
      this.jSplitPane1.setOneTouchExpandable(true);
      this.moreFewerComponent1.setMaximumSize(new Dimension(Integer.MAX_VALUE, 64));
      this.jSplitPane1.setLeftComponent(this.moreFewerComponent1);
      this.add(this.jSplitPane1, "Center");
   }

   private void stopSearchActionPerformed(ActionEvent var1) {
      Criteria var2 = this.moreFewerComponent1.getInputCriteria();
      Object var3 = this.searchTargetCombo.getSelectedItem();
      SearchEvent var4 = new SearchEvent(this, var2, var3);
      this.fireStopSearchEvent(var4);
   }

   private void searchActionPerformed(ActionEvent var1) {
      Criteria var2 = this.moreFewerComponent1.getInputCriteria();
      Object var3 = this.searchTargetCombo.getSelectedItem();
      SearchEvent var4 = new SearchEvent(this, var2, var3);
      this.fireStartSearchEvent(var4);
   }

   protected void fireStartSearchEvent(SearchEvent var1) {
      EventListener[] var2 = this.listenerList
         .getListeners(
            class$com$adventnet$beans$smartsearchcomponent$events$SearchListener == null
               ? (
                  class$com$adventnet$beans$smartsearchcomponent$events$SearchListener = class$(
                     "com.adventnet.beans.smartsearchcomponent.events.SearchListener"
                  )
               )
               : class$com$adventnet$beans$smartsearchcomponent$events$SearchListener
         );
      SmartSearchComponent.FireEventThread var3 = new SmartSearchComponent.FireEventThread(var2, var1, true);
      this.setCursor(this.busyCursor);
      this.search.setEnabled(false);
      this.stopSearch.setEnabled(true);
      var3.start();
   }

   protected void fireStopSearchEvent(SearchEvent var1) {
      EventListener[] var2 = this.listenerList
         .getListeners(
            class$com$adventnet$beans$smartsearchcomponent$events$SearchListener == null
               ? (
                  class$com$adventnet$beans$smartsearchcomponent$events$SearchListener = class$(
                     "com.adventnet.beans.smartsearchcomponent.events.SearchListener"
                  )
               )
               : class$com$adventnet$beans$smartsearchcomponent$events$SearchListener
         );
      SmartSearchComponent.FireEventThread var3 = new SmartSearchComponent.FireEventThread(var2, var1, false);
      this.stopSearch.setEnabled(false);
      this.search.setEnabled(true);
      this.setCursor(this.defaultCursor);
      var3.start();
   }

   public void addSearchListener(SearchListener var1) {
      this.listenerList
         .add(
            class$com$adventnet$beans$smartsearchcomponent$events$SearchListener == null
               ? (
                  class$com$adventnet$beans$smartsearchcomponent$events$SearchListener = class$(
                     "com.adventnet.beans.smartsearchcomponent.events.SearchListener"
                  )
               )
               : class$com$adventnet$beans$smartsearchcomponent$events$SearchListener,
            var1
         );
   }

   public void removeSearchListener(SearchListener var1) {
      this.listenerList
         .remove(
            class$com$adventnet$beans$smartsearchcomponent$events$SearchListener == null
               ? (
                  class$com$adventnet$beans$smartsearchcomponent$events$SearchListener = class$(
                     "com.adventnet.beans.smartsearchcomponent.events.SearchListener"
                  )
               )
               : class$com$adventnet$beans$smartsearchcomponent$events$SearchListener,
            var1
         );
   }

   public void setButtonsPanelVisible(boolean var1) {
      this.buttonsPanel.setVisible(var1);
   }

   public boolean isButtonsPanelVisible() {
      return this.buttonsPanel.isValid();
   }

   public void setHelpButtonVisible(boolean var1) {
      this.help.setVisible(var1);
   }

   public boolean isHelpButtonVisible() {
      return this.help.isVisible();
   }

   public void setSearchTargetPanelVisible(boolean var1) {
      this.searchTargetPanel.setVisible(var1);
   }

   public boolean isSearchTargetPanelVisible() {
      return this.searchTargetPanel.isVisible();
   }

   public void setSearchTargetLabelVisible(boolean var1) {
      this.searchTargetText.setVisible(var1);
   }

   public boolean isSearchTargetLabelVisible() {
      return this.searchTargetText.isVisible();
   }

   public void setSearchTargetComboVisible(boolean var1) {
      this.searchTargetCombo.setVisible(var1);
   }

   public boolean isSearchTargetComboVisible() {
      return this.searchTargetCombo.isVisible();
   }

   public void addSearchTargetComboItems(Object[] var1) {
      for (int var2 = 0; var2 < var1.length; var2++) {
         this.searchTargetCombo.addItem(var1[var2]);
      }
   }

   public void addSearchTargetComboItem(Object var1) {
      this.searchTargetCombo.addItem(var1);
   }

   public Object[] getSearchTargetComboItems() {
      Object[] var1 = new Object[this.searchTargetCombo.getItemCount()];

      for (int var2 = 0; var2 < var1.length; var2++) {
         var1[var2] = this.searchTargetCombo.getItemAt(var2);
      }

      return var1;
   }

   public void setSearchTargetComboItems(Object[] var1) {
      this.searchTargetCombo.removeAllItems();
      this.addSearchTargetComboItems(var1);
   }

   public void setSearchTargetText(String var1) {
      this.searchTargetText.setText(var1);
   }

   public String getSearchTargetText() {
      return this.searchTargetText.getText();
   }

   public void setSearchButtonText(String var1) {
      this.search.setText(var1);
   }

   public String getSearchButtonText() {
      return this.search.getText();
   }

   public void setStopSearchButtonText(String var1) {
      this.stopSearch.setText(var1);
   }

   public String getStopSearchButtonText() {
      return this.stopSearch.getText();
   }

   public void setHelpButtonText(String var1) {
      this.help.setText(var1);
   }

   public String getHelpButtonText() {
      return this.help.getText();
   }

   public void startSearch() {
      Criteria var1 = this.moreFewerComponent1.getInputCriteria();
      Object var2 = this.searchTargetCombo.getSelectedItem();
      SearchEvent var3 = new SearchEvent(this, var1, var2);
      this.fireStartSearchEvent(var3);
   }

   public void stopSearch() {
      Criteria var1 = this.moreFewerComponent1.getInputCriteria();
      Object var2 = this.searchTargetCombo.getSelectedItem();
      SearchEvent var3 = new SearchEvent(this, var1, var2);
      this.fireStopSearchEvent(var3);
   }

   private void setUpTexts() {
      Font var1 = this.search.getFont();
      Font var2 = new Font(var1.getName(), 0, var1.getSize());
      this.search.setFont(var2);
      this.search.setText(this.getString("Search"));
      var1 = this.stopSearch.getFont();
      var2 = new Font(var1.getName(), 0, var1.getSize());
      this.stopSearch.setFont(var2);
      this.stopSearch.setText(this.getString("Stop Search"));
      var1 = this.help.getFont();
      var2 = new Font(var1.getName(), 0, var1.getSize());
      this.help.setFont(var2);
      this.help.setText(this.getString("Help"));
      var1 = this.searchTargetText.getFont();
      var2 = new Font(var1.getName(), 0, var1.getSize());
      this.searchTargetText.setFont(var2);
      this.searchTargetText.setText(this.getString("Search items in"));
      var1 = this.searchTargetCombo.getFont();
      var2 = new Font(var1.getName(), 0, var1.getSize());
      this.searchTargetCombo.setFont(var2);
   }

   public void setResultsComponent(Component var1) {
      this.search.setEnabled(true);
      this.stopSearch.setEnabled(false);
      this.setCursor(this.defaultCursor);
      this.jSplitPane1.setBottomComponent(var1);
   }

   public Component getResultsComponent() {
      return this.jSplitPane1.getBottomComponent();
   }

   public MoreFewerComponent getMoreFewerComponent() {
      return this.moreFewerComponent1;
   }

   public JComboBox getSearchTargetCombo() {
      return this.searchTargetCombo;
   }

   public void setResourceBundle(ResourceBundle var1) {
      this.bundle = var1;
      this.setUpTexts();
   }

   public ResourceBundle getResourceBundle() {
      return this.bundle;
   }

   public String getString(String var1) {
      String var2 = null;
      if (this.bundle != null) {
         try {
            var2 = this.bundle.getString(var1);
         } catch (MissingResourceException var4) {
         }
      }

      return var2 != null && !var2.equals("") ? var2 : var1.trim();
   }

   // $VF: synthetic method
   static void access$000(SmartSearchComponent var0, ActionEvent var1) {
      var0.searchActionPerformed(var1);
   }

   // $VF: synthetic method
   static void access$100(SmartSearchComponent var0, ActionEvent var1) {
      var0.stopSearchActionPerformed(var1);
   }

   // $VF: synthetic method
   static Class class$(String var0) {
      try {
         return Class.forName(var0);
      } catch (ClassNotFoundException var2) {
         throw new NoClassDefFoundError(var2.getMessage());
      }
   }

   class FireEventThread extends Thread {
      private EventListener[] arr;
      private SearchEvent eventObj;
      private boolean start;

      public FireEventThread(EventListener[] var2, SearchEvent var3, boolean var4) {
         this.arr = var2;
         this.eventObj = var3;
         this.start = var4;
      }

      public void run() {
         for (int var1 = 0; var1 < this.arr.length; var1++) {
            if (this.start) {
               ((SearchListener)this.arr[var1]).startSearch(this.eventObj);
            } else {
               ((SearchListener)this.arr[var1]).stopSearch(this.eventObj);
            }
         }
      }
   }
}
