package net.talaatharb.gameengine.editor;

import java.awt.BorderLayout;

import javax.swing.JPanel;

import io.github.andrewauclair.moderndocking.Dockable;
import io.github.andrewauclair.moderndocking.app.Docking;

/** A JPanel that registers itself as a dockable editor panel. */
public abstract class DockPanel extends JPanel implements Dockable {
	private static final long serialVersionUID = 1L;

	private final String id;
	private String title;

	protected DockPanel(String id, String title) {
		super(new BorderLayout());
		this.id = id;
		this.title = title;
		Docking.registerDockable(this);
	}

	@Override
	public String getPersistentID() {
		return id;
	}

	@Override
	public String getTabText() {
		return title;
	}

	protected void setTabText(String title) {
		if (!title.equals(this.title)) {
			this.title = title;
			if (Docking.isDocked(this)) {
				Docking.updateTabInfo(this);
			}
		}
	}

	@Override
	public boolean isWrappableInScrollpane() {
		return false;
	}

	@Override
	public boolean isClosable() {
		return true;
	}
}
