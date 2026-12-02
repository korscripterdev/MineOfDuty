package team.korscripterdev.mineofduty.screens;

import org.lwjgl.glfw.GLFW;
import team.korscripterdev.mineofduty.font.FontWeight;
import team.korscripterdev.mineofduty.gameplay.GameSession;
import team.korscripterdev.mineofduty.inventory.Inventory;
import team.korscripterdev.mineofduty.inventory.ItemPreview;
import team.korscripterdev.mineofduty.item.ItemRegistry;
import team.korscripterdev.mineofduty.npc.Npc;
import team.korscripterdev.mineofduty.settings.Keybinds;
import team.korscripterdev.mineofduty.ui.core.FlexLayout;
import team.korscripterdev.mineofduty.ui.core.GridLayout;
import team.korscripterdev.mineofduty.ui.core.Theme;
import team.korscripterdev.mineofduty.ui.core.UiContext;
import team.korscripterdev.mineofduty.ui.core.Widget;
import team.korscripterdev.mineofduty.ui.render.Icons;
import team.korscripterdev.mineofduty.ui.render.UiRenderer;
import team.korscripterdev.mineofduty.ui.widget.Button;
import team.korscripterdev.mineofduty.ui.widget.ContextMenu;
import team.korscripterdev.mineofduty.ui.widget.Dropdown;
import team.korscripterdev.mineofduty.ui.widget.Label;
import team.korscripterdev.mineofduty.ui.widget.ScrollView;
import team.korscripterdev.mineofduty.ui.widget.TabBar;
import team.korscripterdev.mineofduty.ui.widget.TextField;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.Supplier;

/**
 * Inventory: category tabs, search, sorting, favorites, drag-and-drop between slots, quick slots,
 * a rotating 3D preview with details, using/dropping items and handing items to companions.
 */
public final class InventoryScreen extends OverlayScreen {
	private static final ItemRegistry.Category[] TABS = {null, ItemRegistry.Category.WEAPON, ItemRegistry.Category.CURE, ItemRegistry.Category.MEDICAL, ItemRegistry.Category.FOOD,
			ItemRegistry.Category.AMMO, ItemRegistry.Category.MATERIAL, ItemRegistry.Category.RELIC};
	private int tab;
	private String query = "";
	private int selected = -1;
	private ItemPreview preview;
	private int previewTexture;
	private Inventory.SortMode sort = Inventory.SortMode.CATEGORY;

	public InventoryScreen() {
		panelWidth = 1180;
		panelHeight = 720;
	}

	@Override
	protected String titleKey() {
		return "inventory.title";
	}

	@Override
	public void onOpen() {
		preview = new ItemPreview(engine);
	}

	@Override
	public void onClose() {
		if (preview != null) preview.dispose();
	}

	private boolean ko() {
		return engine.lang().isKorean();
	}

	private Inventory inv() {
		return engine.session().player().inventory;
	}

	@Override
	public void tick(float dt) {
		if (selected >= 0 && inv().slot(selected) != null) {
			previewTexture = preview.render(engine.gameData().items.get(inv().slot(selected).item), dt);
		}
	}

	@Override
	public boolean onUnhandledEvent(team.korscripterdev.mineofduty.input.InputSystem.Event e) {
		if (engine.input().matches(e, Keybinds.Action.INVENTORY)) {
			engine.screens().pop();
			return true;
		}
		return false;
	}

	@Override
	protected void buildBody(Widget body) {
		Widget root = new Widget().layout(FlexLayout.row(22));
		root.fill(0);
		Widget left = new Widget().layout(FlexLayout.column(12));
		left.grow = 1;
		List<Supplier<String>> tabs = new ArrayList<>();
		for (ItemRegistry.Category c : TABS) tabs.add(() -> ui.tr(c == null ? "inventory.all" : "category." + c.name().toLowerCase(java.util.Locale.ROOT)));
		TabBar bar = new TabBar(tabs, i -> {
			tab = i;
			invalidate();
		});
		bar.select(tab);
		left.add(bar);
		Widget tools = new Widget().layout(FlexLayout.row(10));
		tools.prefH = 48;
		TextField search = new TextField(40, false).placeholder(ui.tr("inventory.search"));
		search.setText(query);
		search.onChange(q -> {
			query = q;
			refreshGrid();
		});
		search.grow = 1;
		tools.add(search);
		Dropdown<Inventory.SortMode> sortBox = new Dropdown<>(() -> ui.tr("inventory.sort"), () -> Arrays.asList(Inventory.SortMode.values()),
				m -> ui.tr("sort." + m.name().toLowerCase(java.util.Locale.ROOT)), () -> sort, m -> {
					sort = m;
					inv().sort(m);
					selected = -1;
					refreshGrid();
				});
		sortBox.prefW = 320;
		tools.add(sortBox);
		left.add(tools);
		grid = new Widget().layout(GridLayout.adaptive(86, 86, 8));
		ScrollView sv = new ScrollView(grid);
		sv.grow = 1;
		left.add(sv);
		Widget quickRow = new Widget().layout(FlexLayout.row(8));
		quickRow.prefH = 60;
		for (int i = 0; i < 4; i++) quickRow.add(new QuickSlot(i));
		left.add(quickRow);
		root.add(left);
		Widget right = new Widget().layout(FlexLayout.column(10));
		right.prefW = 360;
		details = right;
		root.add(right);
		body.add(root);
		refreshGrid();
	}

	private Widget grid;
	private Widget details;

	private void refreshGrid() {
		if (grid == null) return;
		grid.clearChildren();
		List<Integer> slots = inv().search(query, TABS[tab], ko());
		if (query.isEmpty() && TABS[tab] == null) {
			slots.clear();
			for (int i = 0; i < inv().size(); i++) slots.add(i);
		}
		for (int i : slots) grid.add(new SlotWidget(i));
		refreshDetails();
	}

	private void refreshDetails() {
		details.clearChildren();
		Inventory.Stack st = selected >= 0 ? inv().slot(selected) : null;
		if (st == null) {
			details.add(new Label(ui.tr("inventory.select")).wrapping().color(ui.theme().textMuted));
			Label w = new Label(ui.tr("inventory.weight", String.format("%.1f", inv().totalWeight()), inv().usedSlots(), inv().size()));
			w.color = ui.theme().textMuted;
			details.add(w);
			return;
		}
		ItemRegistry.ItemDef def = engine.gameData().items.get(st.item);
		Widget previewBox = new Widget() {
			@Override
			protected void renderSelf(UiContext ctx, UiRenderer r) {
				r.roundRect(x, y, w, h, 12, 0x33000000);
				if (previewTexture != 0) r.image(previewTexture, x, y, w, h, 0, 1, 1, 0, 0xFFFFFFFF);
			}
		};
		previewBox.prefH = 260;
		details.add(previewBox);
		details.add(new Label(def.name(ko()) + "  ×" + st.count).style(FontWeight.BOLD, 22).wrapping());
		details.add(new Label(ui.tr("category." + def.category().name().toLowerCase(java.util.Locale.ROOT)) + (def.storyProtected() ? " · " + ui.tr("inventory.protected") : ""))
				.color(def.storyProtected() ? ui.theme().accent : ui.theme().textMuted));
		Label desc = new Label(def.description(ko())).wrapping();
		desc.color = ui.theme().textSecondary;
		desc.lineSpacing = 1.2f;
		details.add(desc);
		Widget actions = new Widget().layout(FlexLayout.row(8));
		actions.prefH = 44;
		if (def.usable()) actions.add(new Button(ui.tr("inventory.use"), () -> {
			engine.session().useItem(st.item);
			refreshGrid();
		}).style(Button.Style.PRIMARY).grow(1));
		actions.add(new Button(ui.tr(inv().isFavorite(st.item) ? "inventory.unfavorite" : "inventory.favorite"), () -> {
			inv().toggleFavorite(st.item);
			refreshGrid();
		}).icon(Icons.Icon.STAR).grow(1));
		details.add(actions);
		Widget actions2 = new Widget().layout(FlexLayout.row(8));
		actions2.prefH = 44;
		Button drop = new Button(ui.tr("inventory.drop"), () -> {
			inv().drop(selected);
			selected = -1;
			refreshGrid();
		}).style(Button.Style.DANGER);
		drop.enabled = inv().canDrop(selected);
		drop.grow = 1;
		actions2.add(drop);
		Button give = new Button(ui.tr("inventory.give"), () -> openGiveMenu(st.item));
		give.enabled = !def.storyProtected() && !engine.session().party().isEmpty();
		give.grow = 1;
		actions2.add(give);
		details.add(actions2);
	}

	private void openGiveMenu(String item) {
		ContextMenu m = new ContextMenu();
		GameSession s = engine.session();
		for (Npc n : s.party()) {
			boolean near = n.position().distance(s.player().position()) < 6f;
			m.item(n.displayName(ko()) + (near ? "" : " (" + ui.tr("inventory.too_far") + ")"), () -> {
				s.giveToNpc(n, item);
				refreshGrid();
			}, near);
		}
		m.open(ui, ui.mouseX(), ui.mouseY());
	}

	private final class SlotWidget extends Widget {
		final int slot;

		SlotWidget(int slot) {
			this.slot = slot;
			focusable = true;
		}

		@Override
		protected boolean acceptsPointer() {
			return true;
		}

		@Override
		public boolean onMouseDown(UiContext ctx, float mx, float my, int button) {
			Inventory.Stack st = inv().slot(slot);
			if (button == GLFW.GLFW_MOUSE_BUTTON_RIGHT && st != null) {
				selected = slot;
				refreshDetails();
				contextMenu(st, mx, my);
				return true;
			}
			if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT && st != null) {
				ctx.beginDrag(slot, r -> {
					ItemRegistry.ItemDef d = engine.gameData().items.get(st.item);
					r.roundRect(ctx.mouseX() - 30, ctx.mouseY() - 30, 60, 60, 10, 0xCC1E2724);
					Icons.draw(r, Icons.Icon.valueOf(d.icon()), ctx.mouseX(), ctx.mouseY(), 28, 0xFF000000 | d.color());
				});
			}
			return true;
		}

		@Override
		public boolean onMouseUp(UiContext ctx, float mx, float my, int button) {
			if (contains(mx, my)) activate(ctx);
			return true;
		}

		@Override
		public void activate(UiContext ctx) {
			selected = slot;
			refreshDetails();
		}

		@Override
		public boolean acceptsDrop(Object payload) {
			return payload instanceof Integer;
		}

		@Override
		public void onDrop(UiContext ctx, Object payload) {
			inv().move((Integer) payload, slot);
			selected = slot;
			refreshGrid();
		}

		private void contextMenu(Inventory.Stack st, float mx, float my) {
			ItemRegistry.ItemDef d = engine.gameData().items.get(st.item);
			ContextMenu m = new ContextMenu();
			if (d.usable()) m.item(ui.tr("inventory.use"), () -> {
				engine.session().useItem(st.item);
				refreshGrid();
			});
			for (int q = 0; q < 4; q++) {
				final int qi = q;
				m.item(ui.tr("inventory.quick", q + 1), () -> inv().setQuick(qi, st.item));
			}
			m.item(ui.tr(inv().isFavorite(st.item) ? "inventory.unfavorite" : "inventory.favorite"), () -> {
				inv().toggleFavorite(st.item);
				refreshGrid();
			});
			m.item(ui.tr("inventory.drop"), () -> {
				inv().drop(slot);
				selected = -1;
				refreshGrid();
			}, inv().canDrop(slot));
			m.open(ui, mx, my);
		}

		@Override
		protected void renderSelf(UiContext ctx, UiRenderer r) {
			Theme t = ctx.theme();
			Inventory.Stack st = inv().slot(slot);
			boolean sel = slot == selected;
			boolean dropTarget = ctx.dragPayload() != null && hovered;
			r.roundRect(x, y, w, h, 10, sel ? 0x40F5C77E : Theme.lerpColor(0x26FFFFFF, 0x3AFFFFFF, hoverAnim.get()));
			r.border(x, y, w, h, 10, sel || dropTarget ? 2 : 1, sel ? t.accent : (dropTarget ? t.restore : t.panelBorder));
			if (st == null) return;
			ItemRegistry.ItemDef d = engine.gameData().items.get(st.item);
			Icons.draw(r, Icons.Icon.valueOf(d.icon()), x + w / 2, y + h / 2 - 6, w * 0.38f, 0xFF000000 | d.color());
			if (st.count > 1) r.text(String.valueOf(st.count), x + w - 8, y + h - 24, FontWeight.BOLD, 13, t.textPrimary, UiRenderer.Align.RIGHT);
			if (inv().isFavorite(st.item)) Icons.draw(r, Icons.Icon.STAR, x + 13, y + 13, 11, t.accent);
			if (d.storyProtected()) Icons.draw(r, Icons.Icon.LOCK, x + w - 13, y + 13, 10, t.textMuted);
			if (hovered) tooltip = d.name(ko());
		}
	}

	private final class QuickSlot extends Widget {
		final int index;

		QuickSlot(int index) {
			this.index = index;
			grow = 1;
		}

		@Override
		protected boolean acceptsPointer() {
			return true;
		}

		@Override
		public boolean acceptsDrop(Object payload) {
			return payload instanceof Integer;
		}

		@Override
		public void onDrop(UiContext ctx, Object payload) {
			Inventory.Stack st = inv().slot((Integer) payload);
			if (st != null) inv().setQuick(index, st.item);
		}

		@Override
		public boolean onMouseDown(UiContext ctx, float mx, float my, int button) {
			if (button == GLFW.GLFW_MOUSE_BUTTON_RIGHT) inv().setQuick(index, null);
			return true;
		}

		@Override
		protected void renderSelf(UiContext ctx, UiRenderer r) {
			Theme t = ctx.theme();
			r.roundRect(x, y, w, h, 10, hovered && ctx.dragPayload() != null ? 0x40F5C77E : 0x22FFFFFF);
			r.text(ui.tr("inventory.quick", index + 1), x + 10, y + 4, FontWeight.SEMI_BOLD, 11, t.textMuted);
			String it = inv().quick(index);
			if (it != null && engine.gameData().items.has(it)) {
				ItemRegistry.ItemDef d = engine.gameData().items.get(it);
				Icons.draw(r, Icons.Icon.valueOf(d.icon()), x + 24, y + h / 2 + 6, 18, 0xFF000000 | d.color());
				r.text(d.name(ko()) + " ×" + inv().count(it), x + 42, y + h / 2 - 4, FontWeight.MEDIUM, 13, t.textPrimary);
			}
		}
	}
}
