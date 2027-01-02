extends Control

var player: AnimatedSprite2D
var name_tag: Control
var world_container: Control
var money_label: Label
var map_menu: Control
var chat_panel: Control
var confirm_panel: Control
var inventory_panel: Control
var shop_panel: Control
var profile_panel: Control
var appearance_panel: Control
var settings_panel: Control
var appearance_gender_idx := 0
var appearance_skin_idx := 0
var appearance_hair_idx := 0
var appearance_face_idx := 0
var appearance_clothes_idx := 0
var appearance_facing_idx := 0
var chat_bubble: Control
var chat_bubble_label: Label
var chat_bubble_timer: float = 0.0
var fishing_state: int = 0
var fishing_timer: float = 0.0
var fish_label: Label
var joystick_dir: Vector2 = Vector2.ZERO
var speed: float = 120.0
var current_map_name: String = "kota"
var farm_plot_nodes: Array = []
var facing: String = "s"
var map_levels := {"kota": 1, "ladang": 1, "kolam-1": 1, "kolam-2": 2, "kolam-3": 4, "kolam-4": 6, "kolam-5": 10}
var map_names := {"kota": "Kota", "ladang": "Ladang", "kolam-1": "Kolam 1", "kolam-2": "Kolam 2", "kolam-3": "Kolam 3", "kolam-4": "Kolam 4", "kolam-5": "Kolam 5"}
var map_previews := {"kota": "paving.png", "ladang": "dirt.png", "kolam-1": "wang-water-15.png", "kolam-2": "wang-water-15.png", "kolam-3": "wang-water-15.png", "kolam-4": "wang-water-15.png", "kolam-5": "wang-water-15.png"}
var pending_map: String = ""

func _ready() -> void:
	current_map_name = GameState.current_map
	_build_world()
	_build_ui()
	AudioManager.play_sfx("switch1")
	_play_map_music()

func _build_world() -> void:
	world_container = Control.new()
	world_container.set_anchors_preset(Control.PRESET_FULL_RECT)
	add_child(world_container)
	var bg = TextureRect.new()
	bg.texture = load("res://assets/tiles/grass.png")
	bg.expand_mode = TextureRect.EXPAND_IGNORE_SIZE
	bg.stretch_mode = TextureRect.STRETCH_SCALE
	bg.set_anchors_preset(Control.PRESET_FULL_RECT)
	world_container.add_child(bg)

	if current_map_name.begins_with("kolam"):
		_build_lake()
	elif current_map_name == "kota":
		_build_city()
	elif current_map_name == "ladang":
		_build_farm()
	else:
		var grass = load("res://assets/tiles/grass.png")
		for y in range(0, 540, 64):
			for x in range(0, 960, 64):
				var t = TextureRect.new()
				t.texture = grass
				t.position = Vector2(x, y)
				t.size = Vector2(64, 64)
				t.expand_mode = TextureRect.EXPAND_IGNORE_SIZE
				t.stretch_mode = TextureRect.STRETCH_SCALE
				world_container.add_child(t)

	player = AnimatedSprite2D.new()
	var frames = load("res://assets/chars/" + GameState.character_sprite + ".tres")
	if frames:
		player.sprite_frames = frames
		player.animation = "idle-s"
		player.play("idle-s")
	player.position = Vector2(480, 270)
	player.scale = Vector2(0.35, 0.35)
	player.modulate = _skin_color()
	world_container.add_child(player)

	name_tag = HBoxContainer.new()
	name_tag.position = Vector2(player.position.x - 40, player.position.y - 46)
	var nl = Label.new()
	nl.text = GameState.player_name
	nl.add_theme_font_size_override("font_size", 12)
	nl.add_theme_color_override("font_color", Color(0.98, 0.95, 0.82))
	nl.add_theme_color_override("font_outline_color", Color(0.08, 0.08, 0.1))
	nl.add_theme_constant_override("outline_size", 1)
	name_tag.add_child(nl)
	if GameState.is_gm:
		var badge = Label.new()
		badge.text = " GM"
		badge.add_theme_font_size_override("font_size", 10)
		badge.add_theme_color_override("font_color", Color(1.0, 0.85, 0.25))
		badge.add_theme_color_override("font_outline_color", Color(0.08, 0.08, 0.1))
		badge.add_theme_constant_override("outline_size", 1)
		name_tag.add_child(badge)
	world_container.add_child(name_tag)

	fish_label = Label.new()
	fish_label.position = Vector2(400, 60)
	fish_label.size = Vector2(160, 30)
	add_child(fish_label)

func _build_lake() -> void:
	var cols = 15
	var rows = 9
	var cell = 64
	var vw = cols + 1
	var vh = rows + 1
	var water: Array = []
	for vy in range(vh):
		var row: Array = []
		for vx in range(vw):
			row.append(_is_lake_vertex(vx, vy, cols, rows))
		water.append(row)

	for y in range(rows):
		for x in range(cols):
			var mask = 0
			if water[y][x]: mask |= 1
			if water[y][x + 1]: mask |= 2
			if water[y + 1][x]: mask |= 4
			if water[y + 1][x + 1]: mask |= 8
			var t = TextureRect.new()
			t.texture = load("res://assets/tiles/wang-water-%02d.png" % mask)
			t.position = Vector2(x * cell, y * cell)
			t.size = Vector2(cell, cell)
			t.expand_mode = TextureRect.EXPAND_IGNORE_SIZE
			t.stretch_mode = TextureRect.STRETCH_SCALE
			world_container.add_child(t)

	for i in range(3):
		var bt = TextureRect.new()
		bt.texture = load("res://assets/tiles/road-h.png")
		bt.position = Vector2((5 + i) * cell, 3 * cell)
		bt.size = Vector2(cell, cell)
		bt.expand_mode = TextureRect.EXPAND_IGNORE_SIZE
		bt.stretch_mode = TextureRect.STRETCH_SCALE
		world_container.add_child(bt)

	var decos = ["grass-rock.png", "grass-flowers.png", "grass-tuft.png", "dirt-stones.png"]
	for y in range(rows):
		for x in range(cols):
			var wc = 0
			if water[y][x]: wc += 1
			if water[y][x + 1]: wc += 1
			if water[y + 1][x]: wc += 1
			if water[y + 1][x + 1]: wc += 1
			if wc > 0 and wc < 4 and ((x * 7 + y * 13) % 5) == 0:
				var d = TextureRect.new()
				d.texture = load("res://assets/tiles/" + decos[(x + y) % decos.size()])
				d.position = Vector2(x * cell, y * cell)
				d.size = Vector2(cell, cell)
				d.expand_mode = TextureRect.EXPAND_IGNORE_SIZE
				d.stretch_mode = TextureRect.STRETCH_SCALE
				world_container.add_child(d)

func _build_city() -> void:
	var grass = load("res://assets/tiles/grass.png")
	for y in range(0, 540, 64):
		for x in range(0, 960, 64):
			var t = TextureRect.new()
			t.texture = grass
			t.position = Vector2(x, y)
			t.size = Vector2(64, 64)
			t.expand_mode = TextureRect.EXPAND_IGNORE_SIZE
			t.stretch_mode = TextureRect.STRETCH_SCALE
			world_container.add_child(t)
	# roads
	for x in range(0, 960, 64):
		var rh = TextureRect.new()
		rh.texture = load("res://assets/tiles/road-h.png")
		rh.position = Vector2(x, 256)
		rh.size = Vector2(64, 64)
		rh.expand_mode = TextureRect.EXPAND_IGNORE_SIZE
		rh.stretch_mode = TextureRect.STRETCH_SCALE
		world_container.add_child(rh)
	for y in range(0, 540, 64):
		var rv = TextureRect.new()
		rv.texture = load("res://assets/tiles/road-v.png")
		rv.position = Vector2(448, y)
		rv.size = Vector2(64, 64)
		rv.expand_mode = TextureRect.EXPAND_IGNORE_SIZE
		rv.stretch_mode = TextureRect.STRETCH_SCALE
		world_container.add_child(rv)
	# shops
	var shops = [Vector2(96, 96), Vector2(608, 96), Vector2(96, 320), Vector2(608, 320)]
	for sp in shops:
		var b = TextureRect.new()
		b.texture = load("res://assets/ui/panel.png")
		b.position = sp
		b.size = Vector2(224, 128)
		b.expand_mode = TextureRect.EXPAND_IGNORE_SIZE
		b.stretch_mode = TextureRect.STRETCH_SCALE
		world_container.add_child(b)
		var sign = TextureRect.new()
		sign.texture = load("res://assets/ui/ribbon.png")
		sign.position = Vector2(sp.x + 32, sp.y - 24)
		sign.size = Vector2(160, 40)
		sign.expand_mode = TextureRect.EXPAND_IGNORE_SIZE
		sign.stretch_mode = TextureRect.STRETCH_SCALE
		world_container.add_child(sign)
		var lbl = Label.new()
		lbl.text = "Toko"
		lbl.position = Vector2(sp.x + 88, sp.y - 16)
		lbl.add_theme_font_size_override("font_size", 12)
		lbl.add_theme_color_override("font_color", Color(0.1, 0.1, 0.1))
		world_container.add_child(lbl)
	# seller
	var seller = AnimatedSprite2D.new()
	var sframes = load("res://assets/chars/chef.tres")
	if sframes:
		seller.sprite_frames = sframes
		seller.animation = "idle-s"
		seller.play("idle-s")
	seller.position = Vector2(208, 232)
	seller.scale = Vector2(0.35, 0.35)
	world_container.add_child(seller)

func _build_farm() -> void:
	var grass = load("res://assets/tiles/grass.png")
	for y in range(0, 540, 64):
		for x in range(0, 960, 64):
			var t = TextureRect.new()
			t.texture = grass
			t.position = Vector2(x, y)
			t.size = Vector2(64, 64)
			t.expand_mode = TextureRect.EXPAND_IGNORE_SIZE
			t.stretch_mode = TextureRect.STRETCH_SCALE
			world_container.add_child(t)
	farm_plot_nodes = []
	var plots = []
	for r in range(3):
		for c in range(3):
			plots.append(Vector2(160 + c * 128, 120 + r * 128))
	var i = 0
	for p in plots:
		var dirt = TextureRect.new()
		dirt.texture = load("res://assets/tiles/dirt.png")
		dirt.position = p
		dirt.size = Vector2(96, 96)
		dirt.expand_mode = TextureRect.EXPAND_IGNORE_SIZE
		dirt.stretch_mode = TextureRect.STRETCH_SCALE
		world_container.add_child(dirt)
		var plant = TextureRect.new()
		plant.texture = load("res://assets/tiles/grass-tuft.png")
		plant.position = Vector2(p.x + 16, p.y + 16)
		plant.size = Vector2(64, 64)
		plant.expand_mode = TextureRect.EXPAND_IGNORE_SIZE
		plant.stretch_mode = TextureRect.STRETCH_SCALE
		plant.modulate = Color(1, 1, 1, 0.4)
		world_container.add_child(plant)
		farm_plot_nodes.append(plant)
		var btn = Button.new()
		btn.position = p
		btn.size = Vector2(96, 96)
		btn.flat = true
		btn.text = ""
		btn.pressed.connect(_on_farm_plot.bind(i))
		world_container.add_child(btn)
		i += 1
	# animal pen
	var pen = TextureRect.new()
	pen.texture = load("res://assets/ui/panel.png")
	pen.position = Vector2(608, 120)
	pen.size = Vector2(224, 224)
	pen.expand_mode = TextureRect.EXPAND_IGNORE_SIZE
	pen.stretch_mode = TextureRect.STRETCH_SCALE
	world_container.add_child(pen)
	var plbl = Label.new()
	plbl.text = "Kandang"
	plbl.position = Vector2(680, 100)
	plbl.add_theme_font_size_override("font_size", 14)
	world_container.add_child(plbl)

func _is_lake_vertex(vx: int, vy: int, cols: int, rows: int) -> bool:
	if vx == 0 or vx == cols or vy == 0 or vy == rows:
		return false
	var cx = cols / 2.0
	var cy = rows / 2.0
	var rx = 4.2
	var ry = 2.6
	var dx = (vx - cx) / rx
	var dy = (vy - cy) / ry
	var base = dx * dx + dy * dy
	var ang = atan2(vy - cy, vx - cx)
	var wobble = 0.15 * sin(ang * 3.0) + 0.08 * sin(ang * 7.0)
	return base <= (1.0 + wobble)

func _skin_color() -> Color:
	var colors = [Color(1,0.85,0.7), Color(0.9,0.7,0.5), Color(0.7,0.5,0.35), Color(0.45,0.3,0.2)]
	var tints = [Color(0.4,0.25,0.15), Color(0.7,0.5,0.2), Color(0.1,0.1,0.1), Color(0.8,0.3,0.2)]
	var c = Color.WHITE
	if GameState.skin_color < colors.size():
		c = colors[GameState.skin_color]
	if GameState.hair < tints.size():
		c = c * tints[GameState.hair]
	return c

func _build_ui() -> void:
	var money_card = Control.new()
	money_card.position = Vector2(10, 10)
	money_card.custom_minimum_size = Vector2(160, 44)
	add_child(money_card)
	var mbg = TextureRect.new()
	mbg.texture = load("res://assets/ui/panel.png")
	mbg.expand_mode = TextureRect.EXPAND_IGNORE_SIZE
	mbg.stretch_mode = TextureRect.STRETCH_SCALE
	mbg.set_anchors_preset(Control.PRESET_FULL_RECT)
	money_card.add_child(mbg)
	var mm = MarginContainer.new()
	mm.set_anchors_preset(Control.PRESET_FULL_RECT)
	mm.add_theme_constant_override("margin_left", 12)
	mm.add_theme_constant_override("margin_right", 12)
	mm.add_theme_constant_override("margin_top", 8)
	mm.add_theme_constant_override("margin_bottom", 8)
	money_card.add_child(mm)
	money_label = Label.new()
	money_label.text = "Rp " + str(GameState.money)
	mm.add_child(money_label)

	var left_bar = VBoxContainer.new()
	left_bar.position = Vector2(10, 62)
	left_bar.add_theme_constant_override("separation", 6)
	add_child(left_bar)
	var prof_btn = Button.new()
	prof_btn.text = "Profil"
	prof_btn.custom_minimum_size = Vector2(90, 36)
	prof_btn.pressed.connect(_toggle_profile)
	left_bar.add_child(prof_btn)
	var app_btn = Button.new()
	app_btn.text = "Ganti"
	app_btn.custom_minimum_size = Vector2(90, 36)
	app_btn.pressed.connect(_toggle_appearance)
	left_bar.add_child(app_btn)

	var right_bar = VBoxContainer.new()
	right_bar.set_anchors_preset(Control.PRESET_TOP_RIGHT)
	right_bar.offset_left = -100
	right_bar.offset_top = 10
	right_bar.offset_right = -10
	right_bar.add_theme_constant_override("separation", 6)
	add_child(right_bar)
	var map_btn = Button.new()
	map_btn.text = "Peta"
	map_btn.custom_minimum_size = Vector2(90, 36)
	map_btn.pressed.connect(_toggle_map_menu)
	right_bar.add_child(map_btn)
	var fish_btn = Button.new()
	fish_btn.text = "Mancing"
	fish_btn.custom_minimum_size = Vector2(90, 36)
	fish_btn.pressed.connect(_on_fish_button)
	right_bar.add_child(fish_btn)
	var shop_btn = Button.new()
	shop_btn.text = "Toko"
	shop_btn.custom_minimum_size = Vector2(90, 36)
	shop_btn.pressed.connect(_toggle_shop)
	right_bar.add_child(shop_btn)
	var inv_btn = Button.new()
	inv_btn.text = "Tas"
	inv_btn.custom_minimum_size = Vector2(90, 36)
	inv_btn.pressed.connect(_toggle_inventory)
	right_bar.add_child(inv_btn)
	var chat_btn = Button.new()
	chat_btn.text = "Chat"
	chat_btn.custom_minimum_size = Vector2(90, 36)
	chat_btn.pressed.connect(_toggle_chat)
	right_bar.add_child(chat_btn)

	var bottom_bar = HBoxContainer.new()
	bottom_bar.set_anchors_preset(Control.PRESET_BOTTOM_LEFT)
	bottom_bar.offset_left = 10
	bottom_bar.offset_top = -46
	bottom_bar.offset_right = 300
	bottom_bar.offset_bottom = -10
	bottom_bar.add_theme_constant_override("separation", 8)
	add_child(bottom_bar)
	var set_btn = Button.new()
	set_btn.text = "Setelan"
	set_btn.custom_minimum_size = Vector2(80, 36)
	set_btn.pressed.connect(_toggle_settings)
	bottom_bar.add_child(set_btn)
	var mute_btn = Button.new()
	mute_btn.text = "Suara"
	mute_btn.custom_minimum_size = Vector2(80, 36)
	mute_btn.pressed.connect(func(): AudioManager.set_muted(not AudioManager.muted))
	bottom_bar.add_child(mute_btn)
	var back_btn = Button.new()
	back_btn.text = "Keluar"
	back_btn.custom_minimum_size = Vector2(80, 36)
	back_btn.pressed.connect(func(): get_tree().change_scene_to_file("res://scenes/Main.tscn"))
	bottom_bar.add_child(back_btn)

	_build_map_menu()
	_build_chat_panel()
	_build_inventory_panel()
	_build_shop_panel()
	_build_profile_panel()
	_build_appearance_panel()
	_build_settings_panel()

func _close_all_panels() -> void:
	for p in [map_menu, chat_panel, inventory_panel, shop_panel, profile_panel, appearance_panel, settings_panel, confirm_panel]:
		if p:
			p.visible = false

func _make_modal_panel(w: int, h: int) -> Dictionary:
	var root = Control.new()
	root.set_anchors_preset(Control.PRESET_FULL_RECT)
	root.visible = false
	var dim = ColorRect.new()
	dim.color = Color(0, 0, 0, 0.5)
	dim.set_anchors_preset(Control.PRESET_FULL_RECT)
	root.add_child(dim)
	var center = CenterContainer.new()
	center.set_anchors_preset(Control.PRESET_FULL_RECT)
	root.add_child(center)
	var panel = Control.new()
	panel.custom_minimum_size = Vector2(w, h)
	center.add_child(panel)
	var pbg = TextureRect.new()
	pbg.texture = load("res://assets/ui/panel.png")
	pbg.expand_mode = TextureRect.EXPAND_IGNORE_SIZE
	pbg.stretch_mode = TextureRect.STRETCH_SCALE
	pbg.set_anchors_preset(Control.PRESET_FULL_RECT)
	panel.add_child(pbg)
	var pm = MarginContainer.new()
	pm.set_anchors_preset(Control.PRESET_FULL_RECT)
	pm.add_theme_constant_override("margin_left", 24)
	pm.add_theme_constant_override("margin_right", 24)
	pm.add_theme_constant_override("margin_top", 20)
	pm.add_theme_constant_override("margin_bottom", 20)
	panel.add_child(pm)
	var vbox = VBoxContainer.new()
	vbox.add_theme_constant_override("separation", 10)
	pm.add_child(vbox)
	return {"root": root, "vbox": vbox}

func _build_map_menu() -> void:
	var d = _make_modal_panel(760, 460)
	map_menu = d.root
	var vbox = d.vbox
	var title = Label.new()
	title.text = "Pilih Peta"
	title.horizontal_alignment = HORIZONTAL_ALIGNMENT_CENTER
	title.add_theme_font_size_override("font_size", 20)
	vbox.add_child(title)
	var scroll = ScrollContainer.new()
	scroll.size_flags_vertical = Control.SIZE_EXPAND_FILL
	scroll.horizontal_scroll_mode = ScrollContainer.SCROLL_MODE_AUTO
	scroll.vertical_scroll_mode = ScrollContainer.SCROLL_MODE_DISABLED
	vbox.add_child(scroll)
	var card_row = HBoxContainer.new()
	card_row.add_theme_constant_override("separation", 12)
	scroll.add_child(card_row)
	var maps = ["kota", "kolam-1", "kolam-2", "kolam-3", "kolam-4", "kolam-5", "ladang"]
	for m in maps:
		card_row.add_child(_make_map_card(m))
	var close_btn = Button.new()
	close_btn.text = "Tutup"
	close_btn.custom_minimum_size = Vector2(0, 36)
	close_btn.pressed.connect(_toggle_map_menu)
	vbox.add_child(close_btn)
	add_child(map_menu)

	confirm_panel = Control.new()
	confirm_panel.set_anchors_preset(Control.PRESET_FULL_RECT)
	confirm_panel.visible = false
	var cdim = ColorRect.new()
	cdim.color = Color(0, 0, 0, 0.5)
	cdim.set_anchors_preset(Control.PRESET_FULL_RECT)
	confirm_panel.add_child(cdim)
	var ccenter = CenterContainer.new()
	ccenter.set_anchors_preset(Control.PRESET_FULL_RECT)
	confirm_panel.add_child(ccenter)
	var cpanel = Control.new()
	cpanel.custom_minimum_size = Vector2(360, 160)
	ccenter.add_child(cpanel)
	var cbg = TextureRect.new()
	cbg.texture = load("res://assets/ui/panel.png")
	cbg.expand_mode = TextureRect.EXPAND_IGNORE_SIZE
	cbg.stretch_mode = TextureRect.STRETCH_SCALE
	cbg.set_anchors_preset(Control.PRESET_FULL_RECT)
	cpanel.add_child(cbg)
	var cpm = MarginContainer.new()
	cpm.set_anchors_preset(Control.PRESET_FULL_RECT)
	cpm.add_theme_constant_override("margin_left", 20)
	cpm.add_theme_constant_override("margin_right", 20)
	cpm.add_theme_constant_override("margin_top", 16)
	cpm.add_theme_constant_override("margin_bottom", 16)
	cpanel.add_child(cpm)
	var cvbox = VBoxContainer.new()
	cvbox.add_theme_constant_override("separation", 10)
	cpm.add_child(cvbox)
	var clbl = Label.new()
	clbl.name = "ConfirmLabel"
	clbl.text = ""
	clbl.horizontal_alignment = HORIZONTAL_ALIGNMENT_CENTER
	cvbox.add_child(clbl)
	var btn_row = HBoxContainer.new()
	btn_row.add_theme_constant_override("separation", 12)
	cvbox.add_child(btn_row)
	var yes = Button.new()
	yes.text = "Ya"
	yes.size_flags_horizontal = Control.SIZE_EXPAND_FILL
	yes.pressed.connect(_confirm_travel)
	btn_row.add_child(yes)
	var no = Button.new()
	no.text = "Tidak"
	no.size_flags_horizontal = Control.SIZE_EXPAND_FILL
	no.pressed.connect(func(): confirm_panel.visible = false)
	btn_row.add_child(no)
	add_child(confirm_panel)

func _make_map_card(m: String) -> Control:
	var pc = PanelContainer.new()
	pc.custom_minimum_size = Vector2(120, 170)
	var sb = StyleBoxTexture.new()
	sb.texture = load("res://assets/ui/panel.png")
	sb.content_margin_left = 8
	sb.content_margin_right = 8
	sb.content_margin_top = 8
	sb.content_margin_bottom = 8
	pc.add_theme_stylebox_override("panel", sb)
	var vbox = VBoxContainer.new()
	vbox.add_theme_constant_override("separation", 4)
	pc.add_child(vbox)
	var preview = TextureRect.new()
	preview.texture = load("res://assets/tiles/" + map_previews[m])
	preview.custom_minimum_size = Vector2(100, 60)
	preview.expand_mode = TextureRect.EXPAND_IGNORE_SIZE
	preview.stretch_mode = TextureRect.STRETCH_SCALE
	vbox.add_child(preview)
	var name_lbl = Label.new()
	name_lbl.text = map_names[m]
	name_lbl.horizontal_alignment = HORIZONTAL_ALIGNMENT_CENTER
	vbox.add_child(name_lbl)
	var lvl = map_levels[m]
	var status = Label.new()
	if GameState.level >= lvl:
		status.text = "Terbuka"
		status.add_theme_color_override("font_color", Color(0.2, 0.7, 0.2))
	else:
		status.text = "Level " + str(lvl)
		status.add_theme_color_override("font_color", Color(0.8, 0.2, 0.2))
	status.horizontal_alignment = HORIZONTAL_ALIGNMENT_CENTER
	vbox.add_child(status)
	var btn = Button.new()
	btn.text = "Pilih"
	btn.disabled = GameState.level < lvl
	btn.pressed.connect(_ask_travel.bind(m))
	vbox.add_child(btn)
	return pc

func _ask_travel(m: String) -> void:
	pending_map = m
	var lbl = confirm_panel.get_node("ConfirmLabel") as Label
	if lbl:
		lbl.text = "Pindah ke " + map_names[m] + "?"
	confirm_panel.visible = true

func _toggle_map_menu() -> void:
	AudioManager.play_sfx("switch1")
	if map_menu.visible:
		map_menu.visible = false
	else:
		_close_all_panels()
		map_menu.visible = true

func _confirm_travel() -> void:
	confirm_panel.visible = false
	if pending_map != "":
		_travel_to(pending_map)
		pending_map = ""

func _build_profile_panel() -> void:
	var d = _make_modal_panel(420, 340)
	profile_panel = d.root
	var vbox = d.vbox
	var title = Label.new()
	title.text = "Profil"
	title.horizontal_alignment = HORIZONTAL_ALIGNMENT_CENTER
	title.add_theme_font_size_override("font_size", 20)
	vbox.add_child(title)
	var cp = AnimatedSprite2D.new()
	var cframes = load("res://assets/chars/" + GameState.character_sprite + ".tres")
	if cframes:
		cp.sprite_frames = cframes
		cp.animation = "idle-s"
		cp.play("idle-s")
	cp.position = Vector2(60, 40)
	cp.scale = Vector2(0.6, 0.6)
	cp.modulate = _skin_color()
	vbox.add_child(cp)
	var row = HBoxContainer.new()
	vbox.add_child(row)
	var spacer = Control.new()
	spacer.custom_minimum_size = Vector2(140, 0)
	row.add_child(spacer)
	var details = VBoxContainer.new()
	row.add_child(details)
	var name_lbl = Label.new()
	name_lbl.text = "Nama: " + GameState.player_name
	details.add_child(name_lbl)
	var level_lbl = Label.new()
	level_lbl.text = "Level Mancing: " + str(GameState.level)
	details.add_child(level_lbl)
	var money_lbl = Label.new()
	money_lbl.text = "Uang: Rp " + str(GameState.money)
	details.add_child(money_lbl)
	var title_text = ""
	if GameState.titles.size() > 0:
		title_text = str(GameState.titles[0])
	var title_lbl = Label.new()
	title_lbl.text = "Title: " + title_text
	details.add_child(title_lbl)
	var close_btn = Button.new()
	close_btn.text = "Tutup"
	close_btn.custom_minimum_size = Vector2(0, 36)
	close_btn.pressed.connect(_toggle_profile)
	vbox.add_child(close_btn)
	add_child(profile_panel)

func _toggle_profile() -> void:
	AudioManager.play_sfx("switch1")
	if profile_panel.visible:
		profile_panel.visible = false
	else:
		_close_all_panels()
		profile_panel.visible = true

func _build_appearance_panel() -> void:
	var d = _make_modal_panel(760, 460)
	appearance_panel = d.root
	var vbox = d.vbox
	var title = Label.new()
	title.text = "Ganti Penampilan"
	title.horizontal_alignment = HORIZONTAL_ALIGNMENT_CENTER
	title.add_theme_font_size_override("font_size", 20)
	vbox.add_child(title)
	var body = HBoxContainer.new()
	body.size_flags_vertical = Control.SIZE_EXPAND_FILL
	vbox.add_child(body)
	var prev = AnimatedSprite2D.new()
	prev.name = "AppearancePreview"
	prev.scale = Vector2(1.4, 1.4)
	var prev_wrap = Control.new()
	prev_wrap.custom_minimum_size = Vector2(160, 0)
	prev_wrap.size_flags_vertical = Control.SIZE_EXPAND_FILL
	prev.position = Vector2(80, 120)
	prev_wrap.add_child(prev)
	body.add_child(prev_wrap)
	var opts_box = VBoxContainer.new()
	opts_box.size_flags_horizontal = Control.SIZE_EXPAND_FILL
	opts_box.add_theme_constant_override("separation", 8)
	body.add_child(opts_box)
	var opts = ["Gender", "Kulit", "Rambut", "Wajah", "Baju"]
	for o in opts:
		var r = HBoxContainer.new()
		r.add_theme_constant_override("separation", 8)
		var l = Label.new()
		l.text = o
		l.custom_minimum_size = Vector2(80, 0)
		r.add_child(l)
		var v = Label.new()
		v.name = "AppValue_" + o
		v.custom_minimum_size = Vector2(100, 0)
		r.add_child(v)
		var b = Button.new()
		b.text = "Ganti"
		b.custom_minimum_size = Vector2(80, 32)
		b.pressed.connect(_cycle_appearance.bind(o))
		r.add_child(b)
		opts_box.add_child(r)
	var btn_row = HBoxContainer.new()
	btn_row.add_theme_constant_override("separation", 12)
	vbox.add_child(btn_row)
	var save_btn = Button.new()
	save_btn.text = "Simpan"
	save_btn.size_flags_horizontal = Control.SIZE_EXPAND_FILL
	save_btn.pressed.connect(_save_appearance)
	btn_row.add_child(save_btn)
	var close_btn = Button.new()
	close_btn.text = "Tutup"
	close_btn.size_flags_horizontal = Control.SIZE_EXPAND_FILL
	close_btn.pressed.connect(func(): appearance_panel.visible = false)
	btn_row.add_child(close_btn)
	add_child(appearance_panel)
	_init_appearance_indices()
	_update_appearance_values()
	_update_appearance_preview()

func _show_chat_bubble(text: String) -> void:
	if chat_bubble == null:
		chat_bubble = Control.new()
		chat_bubble.position = Vector2(player.position.x - 60, player.position.y - 90)
		var bubble_bg = TextureRect.new()
		bubble_bg.name = "BubbleBg"
		bubble_bg.texture = load("res://assets/ui/panel.png")
		bubble_bg.expand_mode = TextureRect.EXPAND_IGNORE_SIZE
		bubble_bg.stretch_mode = TextureRect.STRETCH_SCALE
		chat_bubble.add_child(bubble_bg)
		chat_bubble_label = Label.new()
		chat_bubble_label.name = "BubbleLabel"
		chat_bubble_label.position = Vector2(8, 6)
		chat_bubble_label.size = Vector2(180, 0)
		chat_bubble_label.autowrap_mode = TextServer.AUTOWRAP_WORD_SMART
		chat_bubble_label.add_theme_font_size_override("font_size", 12)
		chat_bubble_label.add_theme_color_override("font_color", Color(0.1, 0.1, 0.1))
		chat_bubble.add_child(chat_bubble_label)
		var tail = Label.new()
		tail.text = "v"
		tail.position = Vector2(80, 0)
		tail.add_theme_font_size_override("font_size", 14)
		tail.add_theme_color_override("font_color", Color(0.9, 0.85, 0.7))
		chat_bubble.add_child(tail)
		world_container.add_child(chat_bubble)
	chat_bubble_label.text = text
	var lines = text.length() / 24 + 1
	if lines > 4:
		lines = 4
	var h = 16 + lines * 14
	var w = min(220, max(60, text.length() * 7 + 16))
	if w < 60:
		w = 60
	chat_bubble.get_node("BubbleBg").size = Vector2(w, h)
	chat_bubble_label.size = Vector2(w - 16, h - 12)
	chat_bubble.visible = true
	chat_bubble.modulate = Color(1, 1, 1, 1)
	chat_bubble_timer = 4.0

func _build_chat_panel() -> void:
	var d = _make_modal_panel(420, 320)
	chat_panel = d.root
	var vbox = d.vbox
	var title = Label.new()
	title.text = "Chat"
	title.horizontal_alignment = HORIZONTAL_ALIGNMENT_CENTER
	title.add_theme_font_size_override("font_size", 20)
	vbox.add_child(title)
	var chat_log = RichTextLabel.new()
	chat_log.name = "ChatLog"
	chat_log.bbcode_enabled = true
	chat_log.size_flags_vertical = Control.SIZE_EXPAND_FILL
	vbox.add_child(chat_log)
	var input_row = HBoxContainer.new()
	input_row.add_theme_constant_override("separation", 8)
	vbox.add_child(input_row)
	var input = LineEdit.new()
	input.name = "ChatInput"
	input.size_flags_horizontal = Control.SIZE_EXPAND_FILL
	input_row.add_child(input)
	var send = Button.new()
	send.text = "Kirim"
	send.custom_minimum_size = Vector2(80, 0)
	send.pressed.connect(_send_chat)
	input_row.add_child(send)
	add_child(chat_panel)

func _toggle_chat() -> void:
	AudioManager.play_sfx("switch1")
	if chat_panel.visible:
		chat_panel.visible = false
	else:
		_close_all_panels()
		chat_panel.visible = true

func _send_chat() -> void:
	var input = chat_panel.get_node("ChatInput") as LineEdit
	var msg = input.text.strip_edges()
	if msg == "":
		return
	var log = chat_panel.get_node("ChatLog") as RichTextLabel
	var t = Time.get_time_string_from_system()
	var name_style = "[color=#faf2d1][outline_size=1][outline_color=#14141a]" + GameState.player_name + "[/outline_color][/outline_size][/color]"
	if GameState.is_gm:
		name_style += " [color=#ffd940]GM[/color]"
	log.append_text("[font_size=12]" + name_style + " [color=#999999]" + t + "[/color]\n" + "[color=#ffffff]" + msg + "[/color]\n")
	input.text = ""
	_show_chat_bubble(msg)
	AudioManager.play_sfx("click3")

func _build_inventory_panel() -> void:
	var d = _make_modal_panel(420, 320)
	inventory_panel = d.root
	var vbox = d.vbox
	var title = Label.new()
	title.text = "Tas"
	title.horizontal_alignment = HORIZONTAL_ALIGNMENT_CENTER
	title.add_theme_font_size_override("font_size", 20)
	vbox.add_child(title)
	var info = Label.new()
	info.text = "Ikan: 0\nUang: " + str(GameState.money)
	info.name = "InvInfo"
	vbox.add_child(info)
	var close_btn = Button.new()
	close_btn.text = "Tutup"
	close_btn.custom_minimum_size = Vector2(0, 36)
	close_btn.pressed.connect(_toggle_inventory)
	vbox.add_child(close_btn)
	add_child(inventory_panel)

func _toggle_inventory() -> void:
	AudioManager.play_sfx("switch1")
	if inventory_panel.visible:
		inventory_panel.visible = false
	else:
		_close_all_panels()
		inventory_panel.visible = true

func _build_shop_panel() -> void:
	var d = _make_modal_panel(560, 480)
	shop_panel = d.root
	var vbox = d.vbox
	var title = Label.new()
	title.text = "Toko"
	title.horizontal_alignment = HORIZONTAL_ALIGNMENT_CENTER
	title.add_theme_font_size_override("font_size", 20)
	vbox.add_child(title)
	var money_row = Label.new()
	money_row.name = "ShopMoney"
	money_row.text = "Rp " + str(GameState.money)
	vbox.add_child(money_row)
	var scroll = ScrollContainer.new()
	scroll.size_flags_vertical = Control.SIZE_EXPAND_FILL
	vbox.add_child(scroll)
	var list = VBoxContainer.new()
	list.name = "ShopList"
	list.add_theme_constant_override("separation", 6)
	scroll.add_child(list)
	var btn_row = HBoxContainer.new()
	btn_row.add_theme_constant_override("separation", 8)
	vbox.add_child(btn_row)
	var sell_fish = Button.new()
	sell_fish.text = "Jual Ikan"
	sell_fish.size_flags_horizontal = Control.SIZE_EXPAND_FILL
	sell_fish.pressed.connect(_sell_fish)
	btn_row.add_child(sell_fish)
	var sell_prod = Button.new()
	sell_prod.text = "Jual Panen"
	sell_prod.size_flags_horizontal = Control.SIZE_EXPAND_FILL
	sell_prod.pressed.connect(_sell_produce)
	btn_row.add_child(sell_prod)
	var close_btn = Button.new()
	close_btn.text = "Tutup"
	close_btn.size_flags_horizontal = Control.SIZE_EXPAND_FILL
	close_btn.pressed.connect(_toggle_shop)
	btn_row.add_child(close_btn)
	add_child(shop_panel)
	_populate_shop()

func _populate_shop() -> void:
	var vbox = shop_panel.get_node("ShopList") as VBoxContainer
	if not vbox:
		return
	for c in vbox.get_children():
		c.queue_free()
	var shop_items = [
		{"kind": "rod", "id": "Joran Bambu", "name": "Joran Bambu", "price": 0, "gender": "all", "icon": "res://assets/tiles/grass-tuft.png"},
		{"kind": "bait", "id": "Umpan Cacing", "name": "Umpan Cacing", "price": 20, "gender": "all", "icon": "res://assets/tiles/grass-tuft.png"},
		{"kind": "clothes", "id": "biru", "name": "Baju Biru", "price": 80, "gender": "male", "icon": "res://assets/chars/doctor.png"},
		{"kind": "clothes", "id": "kuning", "name": "Baju Kuning", "price": 160, "gender": "female", "icon": "res://assets/chars/gardener.png"},
		{"kind": "hair", "id": "ikal", "name": "Rambut Ikal", "price": 60, "gender": "all", "icon": "res://assets/chars/jogger.png"},
		{"kind": "seed", "id": "Bibit Cabai", "name": "Bibit Cabai", "price": 10, "gender": "all", "icon": "res://assets/tiles/grass-flowers.png"},
	]
	for it in shop_items:
		if it.gender != "all" and it.gender != GameState.gender:
			continue
		var row = HBoxContainer.new()
		row.add_theme_constant_override("separation", 8)
		var icon = TextureRect.new()
		icon.texture = load(it.icon)
		icon.custom_minimum_size = Vector2(40, 40)
		icon.expand_mode = TextureRect.EXPAND_IGNORE_SIZE
		icon.stretch_mode = TextureRect.STRETCH_SCALE
		row.add_child(icon)
		var name_lbl = Label.new()
		name_lbl.text = it.name
		name_lbl.size_flags_horizontal = Control.SIZE_EXPAND_FILL
		row.add_child(name_lbl)
		var price_lbl = Label.new()
		price_lbl.text = "Rp " + str(it.price)
		price_lbl.custom_minimum_size = Vector2(70, 0)
		row.add_child(price_lbl)
		var buy_btn = Button.new()
		buy_btn.text = "Beli"
		buy_btn.custom_minimum_size = Vector2(70, 0)
		buy_btn.pressed.connect(_buy_item.bind(it))
		row.add_child(buy_btn)
		vbox.add_child(row)

func _toggle_shop() -> void:
	AudioManager.play_sfx("switch1")
	_populate_shop()
	var m = shop_panel.get_node_or_null("ShopMoney") as Label
	if m:
		m.text = "Rp " + str(GameState.money)
	if shop_panel.visible:
		shop_panel.visible = false
	else:
		_close_all_panels()
		shop_panel.visible = true

func _build_settings_panel() -> void:
	var d = _make_modal_panel(440, 320)
	settings_panel = d.root
	var vbox = d.vbox
	var title = Label.new()
	title.text = "Pengaturan"
	title.horizontal_alignment = HORIZONTAL_ALIGNMENT_CENTER
	title.add_theme_font_size_override("font_size", 20)
	vbox.add_child(title)
	var ml = Label.new()
	ml.text = "Volume Musik"
	vbox.add_child(ml)
	var ms = HSlider.new()
	ms.min_value = 0
	ms.max_value = 1
	ms.step = 0.05
	ms.value = 0.7
	vbox.add_child(ms)
	var el = Label.new()
	el.text = "Volume Efek"
	vbox.add_child(el)
	var es = HSlider.new()
	es.min_value = 0
	es.max_value = 1
	es.step = 0.05
	es.value = 0.8
	vbox.add_child(es)
	var mute = CheckButton.new()
	mute.text = "Bisukan Semua"
	vbox.add_child(mute)
	var close_btn = Button.new()
	close_btn.text = "Tutup"
	close_btn.custom_minimum_size = Vector2(0, 36)
	close_btn.pressed.connect(_toggle_settings)
	vbox.add_child(close_btn)
	add_child(settings_panel)

func _toggle_settings() -> void:
	AudioManager.play_sfx("switch1")
	if settings_panel.visible:
		settings_panel.visible = false
	else:
		_close_all_panels()
		settings_panel.visible = true

func _fade_in_panel(p: Control) -> void:
	p.visible = true
	p.modulate = Color(1, 1, 1, 0)
	var t = create_tween()
	t.tween_property(p, "modulate:a", 1.0, 0.15)

func _fade_out_panel(p: Control) -> void:
	var t = create_tween()
	t.tween_property(p, "modulate:a", 0.0, 0.15)
	t.tween_callback(func(): p.visible = false)

func _on_farm_plot(idx: int) -> void:
	AudioManager.play_sfx("switch2")
	# animate plot
	if idx >= 0 and idx < farm_plot_nodes.size():
		var node = farm_plot_nodes[idx] as TextureRect
		if node:
			var t = create_tween()
			t.tween_property(node, "scale", Vector2(1.2, 1.2), 0.1)
			t.tween_property(node, "scale", Vector2(1.0, 1.0), 0.1)
	# try plant
	var payload = {"token": GameState.token, "action": "farmPlant", "plot": idx, "seed": "cabai"}
	var res = await Network.http_post("/api/action", payload)
	if res.has("data") and res.data.has("ok") and res.data.ok:
		if res.data.has("player"):
			_apply_player(res.data.player)
		AudioManager.play_sfx("click1")
		return
	# try water
	payload = {"token": GameState.token, "action": "farmWater", "plot": idx}
	res = await Network.http_post("/api/action", payload)
	if res.has("data") and res.data.has("ok") and res.data.ok:
		if res.data.has("player"):
			_apply_player(res.data.player)
		AudioManager.play_sfx("switch1")
		return
	# try harvest
	payload = {"token": GameState.token, "action": "farmHarvest", "plot": idx}
	res = await Network.http_post("/api/action", payload)
	if res.has("data") and res.data.has("ok") and res.data.ok:
		if res.data.has("player"):
			_apply_player(res.data.player)
		AudioManager.play_sfx("click2")
		if idx >= 0 and idx < farm_plot_nodes.size():
			var node2 = farm_plot_nodes[idx] as TextureRect
			if node2:
				node2.modulate = Color(1, 1, 1, 0.4)
	else:
		AudioManager.play_sfx("switch3")

func _travel_to(map: String) -> void:
	var was_kolam = current_map_name.begins_with("kolam")
	current_map_name = map
	GameState.current_map = map
	map_menu.visible = false
	AudioManager.play_sfx("switch2")
	var now_kolam = map.begins_with("kolam")
	if was_kolam != now_kolam:
		get_tree().call_deferred("change_scene_to_file", "res://scenes/World.tscn")
		return
	if map.begins_with("kolam"):
		world_container.modulate = Color(0.7, 0.85, 1.0)
	elif map == "ladang":
		world_container.modulate = Color(0.9, 1.0, 0.7)
	else:
		world_container.modulate = Color.WHITE
	_play_map_music()

func _apply_player(p: Dictionary) -> void:
	if p.has("money"): GameState.money = int(p.money)
	money_label.text = "Rp " + str(GameState.money)
	var m = shop_panel.get_node_or_null("ShopMoney") as Label
	if m: m.text = "Rp " + str(GameState.money)

func _on_fish_button() -> void:
	if fishing_state == 0:
		fishing_state = 1
		fishing_timer = 0.0
		fish_label.text = "Melempar joran..."
		AudioManager.play_sfx("switch2")
	elif fishing_state == 2:
		fishing_state = 3
		fish_label.text = "Menarik..."
		AudioManager.play_sfx("switch2")
	else:
		pass

func _process(delta: float) -> void:
	var dir = Vector2.ZERO
	if Input.is_action_pressed("move_left"): dir.x -= 1
	if Input.is_action_pressed("move_right"): dir.x += 1
	if Input.is_action_pressed("move_up"): dir.y -= 1
	if Input.is_action_pressed("move_down"): dir.y += 1
	if dir != Vector2.ZERO:
		dir = dir.normalized()
		player.position += dir * speed * delta
		if abs(dir.x) > abs(dir.y):
			facing = "e" if dir.x > 0 else "w"
		else:
			facing = "s" if dir.y > 0 else "n"
		if player.animation != "walk-" + facing:
			player.play("walk-" + facing)
	else:
		if player.animation != "idle-" + facing:
			player.play("idle-" + facing)
	if name_tag:
		name_tag.position = Vector2(player.position.x - name_tag.size.x * 0.5, player.position.y - 44)
	if chat_bubble and chat_bubble.visible:
		chat_bubble.position = Vector2(player.position.x - chat_bubble.get_node("BubbleBg").size.x * 0.5, player.position.y - chat_bubble.get_node("BubbleBg").size.y - 50)
		chat_bubble_timer -= delta
		if chat_bubble_timer <= 0.0:
			chat_bubble.visible = false
		else:
			var a = clamp(chat_bubble_timer / 1.0, 0.0, 1.0)
			if chat_bubble_timer < 1.0:
				chat_bubble.modulate = Color(1, 1, 1, a)
	if fishing_state == 1:
		fishing_timer += delta
		if fishing_timer > 1.0:
			fishing_state = 2
			fishing_timer = 0.0
			fish_label.text = "Menunggu sambaran..."
			AudioManager.play_sfx("switch1")
	elif fishing_state == 2:
		fishing_timer += delta
		if fishing_timer > randf_range(2.0, 4.0):
			fishing_state = 3
			fish_label.text = "Ikan menyambar! Tarik!"
			AudioManager.play_sfx("switch3")
	elif fishing_state == 3:
		fishing_timer += delta
		if fishing_timer > 1.5:
			GameState.money += 10
			money_label.text = "Rp " + str(GameState.money)
			fish_label.text = "Dapat ikan! +Rp10"
			AudioManager.play_sfx("switch1")
			_show_chat_bubble("Dapat ikan! +Rp10")
			fishing_state = 0
			fishing_timer = 0.0

func _buy_item(it: Dictionary) -> void:
	AudioManager.play_sfx("switch2")
	var payload = {"token": GameState.token, "action": "buy", "kind": it.kind, "id": it.id, "label": it.name}
	var res = await Network.http_post("/api/action", payload)
	if res.has("data") and res.data.has("ok") and res.data.ok:
		if res.data.has("player"):
			GameState.money = res.data.player.money
		money_label.text = "Rp " + str(GameState.money)
		var m = shop_panel.get_node_or_null("ShopMoney") as Label
		if m:
			m.text = "Rp " + str(GameState.money)
		AudioManager.play_sfx("click1")
	else:
		AudioManager.play_sfx("switch3")

func _sell_fish() -> void:
	AudioManager.play_sfx("switch2")
	var payload = {"token": GameState.token, "action": "sell"}
	var res = await Network.http_post("/api/action", payload)
	if res.has("data") and res.data.has("ok") and res.data.ok:
		if res.data.has("player"):
			GameState.money = res.data.player.money
		money_label.text = "Rp " + str(GameState.money)
		var m = shop_panel.get_node_or_null("ShopMoney") as Label
		if m:
			m.text = "Rp " + str(GameState.money)
		AudioManager.play_sfx("click2")

func _sell_produce() -> void:
	AudioManager.play_sfx("switch2")
	var payload = {"token": GameState.token, "action": "sellProduce"}
	var res = await Network.http_post("/api/action", payload)
	if res.has("data") and res.data.has("ok") and res.data.ok:
		if res.data.has("player"):
			GameState.money = res.data.player.money
		money_label.text = "Rp " + str(GameState.money)
		var m = shop_panel.get_node_or_null("ShopMoney") as Label
		if m:
			m.text = "Rp " + str(GameState.money)
		AudioManager.play_sfx("click2")

func _play_map_music() -> void:
	match current_map_name:
		"kota":
			AudioManager.play_music("kota")
		"ladang":
			AudioManager.play_music("ladang")
		_:
			if current_map_name.begins_with("kolam"):
				AudioManager.play_music("kolam")
			else:
				AudioManager.play_music("login")

func _init_appearance_indices() -> void:
	appearance_gender_idx = 0 if GameState.gender != "female" else 1
	appearance_skin_idx = GameState.skin_color
	appearance_hair_idx = GameState.hair
	appearance_face_idx = GameState.face
	appearance_clothes_idx = GameState.clothes

func _cycle_appearance(what: String) -> void:
	match what:
		"Gender":
			appearance_gender_idx = (appearance_gender_idx + 1) % 2
			GameState.gender = "female" if appearance_gender_idx == 1 else "male"
		"Kulit":
			appearance_skin_idx = (appearance_skin_idx + 1) % 4
			GameState.skin_color = appearance_skin_idx
		"Rambut":
			appearance_hair_idx = (appearance_hair_idx + 1) % 4
			GameState.hair = appearance_hair_idx
		"Wajah":
			appearance_face_idx = (appearance_face_idx + 1) % 4
			GameState.face = appearance_face_idx
		"Baju":
			var sprites = _appearance_sprites()
			appearance_clothes_idx = (appearance_clothes_idx + 1) % sprites.size()
			GameState.clothes = appearance_clothes_idx
	_update_appearance_values()
	_update_appearance_preview()

func _appearance_sprites() -> Array:
	var male = ["chef", "doctor", "firefighter", "mayor", "jogger"]
	var female = ["gardener", "grandma", "tourist", "doctor", "jogger"]
	return female if appearance_gender_idx == 1 else male

func _update_appearance_values() -> void:
	var v
	v = appearance_panel.get_node_or_null("AppValue_Gender") as Label
	if v: v.text = "Laki-laki" if appearance_gender_idx == 0 else "Perempuan"
	v = appearance_panel.get_node_or_null("AppValue_Kulit") as Label
	if v: v.text = str(appearance_skin_idx + 1)
	v = appearance_panel.get_node_or_null("AppValue_Rambut") as Label
	if v: v.text = str(appearance_hair_idx + 1)
	v = appearance_panel.get_node_or_null("AppValue_Wajah") as Label
	if v: v.text = str(appearance_face_idx + 1)
	var sprites = _appearance_sprites()
	v = appearance_panel.get_node_or_null("AppValue_Baju") as Label
	if v: v.text = sprites[appearance_clothes_idx % sprites.size()].capitalize()

func _update_appearance_preview() -> void:
	var prev = appearance_panel.get_node_or_null("AppearancePreview") as AnimatedSprite2D
	var sprites = _appearance_sprites()
	var idx = (appearance_clothes_idx + appearance_hair_idx + appearance_face_idx) % sprites.size()
	var sprite_name = sprites[idx]
	GameState.character_sprite = sprite_name
	var frames = load("res://assets/chars/" + sprite_name + ".tres")
	if frames and prev:
		prev.sprite_frames = frames
		prev.play("idle-s")
	var skin_colors = [Color(1,0.85,0.7), Color(0.9,0.7,0.5), Color(0.7,0.5,0.35), Color(0.45,0.3,0.2)]
	var hair_tints = [Color(0.4,0.25,0.15), Color(0.7,0.5,0.2), Color(0.1,0.1,0.1), Color(0.8,0.3,0.2)]
	if prev:
		prev.modulate = skin_colors[appearance_skin_idx] * hair_tints[appearance_hair_idx]
		prev.scale = Vector2(1.3 + appearance_face_idx * 0.05, 1.3 + appearance_face_idx * 0.05)

func _save_appearance() -> void:
	GameState.gender = "female" if appearance_gender_idx == 1 else "male"
	GameState.skin_color = appearance_skin_idx
	GameState.hair = appearance_hair_idx
	GameState.face = appearance_face_idx
	GameState.clothes = appearance_clothes_idx
	var sprites = _appearance_sprites()
	var idx = (appearance_clothes_idx + appearance_hair_idx + appearance_face_idx) % sprites.size()
	GameState.character_sprite = sprites[idx]
	var payload = {
		"token": GameState.token,
		"username": GameState.player_name,
		"character": {
			"gender": GameState.gender,
			"skin": GameState.skin_color,
			"hair": GameState.hair,
			"face": GameState.face,
			"clothes": GameState.clothes,
			"sprite": GameState.character_sprite
		}
	}
	var res = await Network.http_post("/api/save_character", payload)
	if res.has("data") and res.data.has("ok") and res.data.ok:
		var frames = load("res://assets/chars/" + GameState.character_sprite + ".tres")
		if frames and player:
			player.sprite_frames = frames
			player.play("idle-s")
		player.modulate = _skin_color()
		appearance_panel.visible = false
		AudioManager.play_sfx("switch2")

func _toggle_appearance() -> void:
	AudioManager.play_sfx("switch1")
	_init_appearance_indices()
	_update_appearance_values()
	_update_appearance_preview()
	if appearance_panel.visible:
		appearance_panel.visible = false
	else:
		_close_all_panels()
		appearance_panel.visible = true
