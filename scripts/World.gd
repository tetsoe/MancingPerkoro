extends Control

var player: AnimatedSprite2D
var name_tag: Control
var world_container: Control
var money_label: Label
var map_menu: Control
var chat_panel: Control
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
	var money_panel = TextureRect.new()
	money_panel.texture = load("res://assets/ui/panel.png")
	money_panel.position = Vector2(10, 10)
	money_panel.size = Vector2(160, 40)
	add_child(money_panel)
	money_label = Label.new()
	money_label.text = "Rp " + str(GameState.money)
	money_label.position = Vector2(20, 18)
	add_child(money_label)

	var prof_btn = Button.new()
	prof_btn.text = "Profil"
	prof_btn.position = Vector2(10, 55)
	prof_btn.size = Vector2(90, 40)
	var prof_tex = load("res://assets/ui/button-blue-normal.png")
	if prof_tex:
		prof_btn.icon = prof_tex
		prof_btn.expand_icon = true
	prof_btn.pressed.connect(_toggle_profile)
	add_child(prof_btn)

	var app_btn = Button.new()
	app_btn.text = "Ganti"
	app_btn.position = Vector2(10, 100)
	app_btn.size = Vector2(90, 40)
	var abt = load("res://assets/ui/button-blue-normal.png")
	if abt:
		app_btn.icon = abt
		app_btn.expand_icon = true
	app_btn.pressed.connect(_toggle_appearance)
	add_child(app_btn)

	var map_btn = Button.new()
	map_btn.text = "Peta"
	map_btn.position = Vector2(850, 10)
	map_btn.size = Vector2(90, 40)
	var mbt = load("res://assets/ui/button-blue-normal.png")
	if mbt:
		map_btn.icon = mbt
		map_btn.expand_icon = true
	map_btn.pressed.connect(_toggle_map_menu)
	add_child(map_btn)

	var fish_btn = Button.new()
	fish_btn.text = "Mancing"
	fish_btn.position = Vector2(850, 60)
	fish_btn.size = Vector2(90, 40)
	var fbt = load("res://assets/ui/button-blue-normal.png")
	if fbt:
		fish_btn.icon = fbt
		fish_btn.expand_icon = true
	fish_btn.pressed.connect(_on_fish_button)
	add_child(fish_btn)

	var shop_btn = Button.new()
	shop_btn.text = "Toko"
	shop_btn.position = Vector2(850, 110)
	shop_btn.size = Vector2(90, 40)
	var sbt = load("res://assets/ui/button-blue-normal.png")
	if sbt:
		shop_btn.icon = sbt
		shop_btn.expand_icon = true
	shop_btn.pressed.connect(_toggle_shop)
	add_child(shop_btn)

	var inv_btn = Button.new()
	inv_btn.text = "Tas"
	inv_btn.position = Vector2(850, 160)
	inv_btn.size = Vector2(90, 40)
	var ibt = load("res://assets/ui/button-blue-normal.png")
	if ibt:
		inv_btn.icon = ibt
		inv_btn.expand_icon = true
	inv_btn.pressed.connect(_toggle_inventory)
	add_child(inv_btn)

	var chat_btn = Button.new()
	chat_btn.text = "Chat"
	chat_btn.position = Vector2(850, 210)
	chat_btn.size = Vector2(90, 40)
	var cbt = load("res://assets/ui/button-blue-normal.png")
	if cbt:
		chat_btn.icon = cbt
		chat_btn.expand_icon = true
	chat_btn.pressed.connect(_toggle_chat)
	add_child(chat_btn)

	var mute_btn = Button.new()
	mute_btn.text = "Suara"
	mute_btn.position = Vector2(10, 490)
	mute_btn.size = Vector2(80, 40)
	mute_btn.pressed.connect(func(): AudioManager.set_muted(not AudioManager.muted))
	add_child(mute_btn)

	var back_btn = Button.new()
	back_btn.text = "Keluar"
	back_btn.position = Vector2(100, 490)
	back_btn.size = Vector2(80, 40)
	back_btn.pressed.connect(func(): get_tree().change_scene_to_file("res://scenes/Login.tscn"))
	add_child(back_btn)

	var set_btn = Button.new()
	set_btn.text = "Setelan"
	set_btn.position = Vector2(10, 445)
	set_btn.size = Vector2(80, 40)
	set_btn.pressed.connect(_toggle_settings)
	add_child(set_btn)

	_build_map_menu()
	_build_chat_panel()
	_build_inventory_panel()
	_build_shop_panel()
	_build_profile_panel()
	_build_appearance_panel()
	_build_settings_panel()

var map_levels := {"kota": 1, "ladang": 1, "kolam-1": 1, "kolam-2": 2, "kolam-3": 4, "kolam-4": 6, "kolam-5": 10}
var map_names := {"kota": "Kota", "ladang": "Ladang", "kolam-1": "Kolam 1", "kolam-2": "Kolam 2", "kolam-3": "Kolam 3", "kolam-4": "Kolam 4", "kolam-5": "Kolam 5"}
var map_previews := {"kota": "paving.png", "ladang": "dirt.png", "kolam-1": "wang-water-15.png", "kolam-2": "wang-water-15.png", "kolam-3": "wang-water-15.png", "kolam-4": "wang-water-15.png", "kolam-5": "wang-water-15.png"}
var pending_map: String = ""
var confirm_panel: Control

func _build_map_menu() -> void:
	map_menu = Control.new()
	map_menu.position = Vector2(120, 60)
	map_menu.size = Vector2(720, 420)
	map_menu.visible = false
	var bg = TextureRect.new()
	bg.texture = load("res://assets/ui/panel.png")
	bg.position = Vector2(0, 0)
	bg.size = Vector2(720, 420)
	map_menu.add_child(bg)
	var lbl = Label.new()
	lbl.text = "Pilih Peta"
	lbl.position = Vector2(300, 10)
	lbl.add_theme_font_size_override("font_size", 20)
	map_menu.add_child(lbl)
	var maps = ["kota", "kolam-1", "kolam-2", "kolam-3", "kolam-4", "kolam-5", "ladang"]
	var x = 20
	var y = 50
	for m in maps:
		var card = _make_map_card(m, Vector2(x, y))
		map_menu.add_child(card)
		x += 100
		if x > 620:
			x = 20
			y += 130
	add_child(map_menu)
	confirm_panel = Control.new()
	confirm_panel.position = Vector2(280, 180)
	confirm_panel.size = Vector2(400, 160)
	confirm_panel.visible = false
	var cbg = TextureRect.new()
	cbg.texture = load("res://assets/ui/panel.png")
	cbg.position = Vector2(0, 0)
	cbg.size = Vector2(400, 160)
	confirm_panel.add_child(cbg)
	var clbl = Label.new()
	clbl.name = "ConfirmLabel"
	clbl.position = Vector2(40, 20)
	clbl.size = Vector2(320, 40)
	clbl.add_theme_font_size_override("font_size", 16)
	confirm_panel.add_child(clbl)
	var yes = Button.new()
	yes.text = "Ya"
	yes.position = Vector2(80, 90)
	yes.size = Vector2(100, 40)
	yes.pressed.connect(_confirm_travel)
	confirm_panel.add_child(yes)
	var no = Button.new()
	no.text = "Tidak"
	no.position = Vector2(220, 90)
	no.size = Vector2(100, 40)
	no.pressed.connect(func(): confirm_panel.visible = false)
	confirm_panel.add_child(no)
	add_child(confirm_panel)

func _make_map_card(m: String, pos: Vector2) -> Control:
	var card = Control.new()
	card.position = pos
	card.size = Vector2(90, 120)
	var preview = TextureRect.new()
	preview.texture = load("res://assets/tiles/" + map_previews[m])
	preview.position = Vector2(10, 5)
	preview.size = Vector2(70, 50)
	preview.expand_mode = TextureRect.EXPAND_IGNORE_SIZE
	preview.stretch_mode = TextureRect.STRETCH_SCALE
	card.add_child(preview)
	var name_lbl = Label.new()
	name_lbl.text = map_names[m]
	name_lbl.position = Vector2(5, 60)
	name_lbl.add_theme_font_size_override("font_size", 11)
	card.add_child(name_lbl)
	var lvl = map_levels[m]
	var status = Label.new()
	if GameState.level >= lvl:
		status.text = "Terbuka"
		status.add_theme_color_override("font_color", Color(0.2, 0.7, 0.2))
	else:
		status.text = "Level " + str(lvl)
		status.add_theme_color_override("font_color", Color(0.8, 0.2, 0.2))
	status.position = Vector2(5, 80)
	status.add_theme_font_size_override("font_size", 10)
	card.add_child(status)
	var btn = Button.new()
	btn.position = Vector2(5, 95)
	btn.size = Vector2(80, 22)
	btn.text = "Pilih"
	btn.disabled = GameState.level < lvl
	btn.pressed.connect(_ask_travel.bind(m))
	card.add_child(btn)
	return card

func _ask_travel(m: String) -> void:
	pending_map = m
	var lbl = confirm_panel.get_node("ConfirmLabel") as Label
	lbl.text = "Pindah ke " + map_names[m] + "?"
	confirm_panel.visible = true

func _confirm_travel() -> void:
	confirm_panel.visible = false
	if pending_map != "":
		_travel_to(pending_map)
		pending_map = ""

func _build_profile_panel() -> void:
	profile_panel = Control.new()
	profile_panel.position = Vector2(200, 80)
	profile_panel.size = Vector2(400, 320)
	profile_panel.visible = false
	var bg = TextureRect.new()
	bg.texture = load("res://assets/ui/panel.png")
	bg.position = Vector2(0, 0)
	bg.size = Vector2(400, 320)
	profile_panel.add_child(bg)
	# character preview
	var cp = AnimatedSprite2D.new()
	var cframes = load("res://assets/chars/" + GameState.character_sprite + ".tres")
	if cframes:
		cp.sprite_frames = cframes
		cp.animation = "idle-s"
		cp.play("idle-s")
	cp.position = Vector2(80, 120)
	cp.scale = Vector2(0.6, 0.6)
	cp.modulate = _skin_color()
	profile_panel.add_child(cp)
	var y = 40
	var name_lbl = Label.new()
	name_lbl.text = "Nama: " + GameState.player_name
	name_lbl.position = Vector2(160, y)
	name_lbl.add_theme_font_size_override("font_size", 14)
	profile_panel.add_child(name_lbl)
	y += 30
	var level_lbl = Label.new()
	level_lbl.text = "Level Mancing: " + str(GameState.level)
	level_lbl.position = Vector2(160, y)
	level_lbl.add_theme_font_size_override("font_size", 14)
	profile_panel.add_child(level_lbl)
	y += 30
	var money_lbl = Label.new()
	money_lbl.text = "Uang: Rp " + str(GameState.money)
	money_lbl.position = Vector2(160, y)
	money_lbl.add_theme_font_size_override("font_size", 14)
	profile_panel.add_child(money_lbl)
	y += 30
	var title_text = ""
	if GameState.titles.size() > 0:
		title_text = str(GameState.titles[0])
	var title_lbl = Label.new()
	title_lbl.text = "Title: " + title_text
	title_lbl.position = Vector2(160, y)
	title_lbl.add_theme_font_size_override("font_size", 14)
	profile_panel.add_child(title_lbl)
	add_child(profile_panel)

func _toggle_profile() -> void:
	AudioManager.play_sfx("switch1")
	if profile_panel.visible:
		_fade_out_panel(profile_panel)
	else:
		_fade_in_panel(profile_panel)

func _build_appearance_panel() -> void:
	appearance_panel = Control.new()
	appearance_panel.position = Vector2(120, 60)
	appearance_panel.size = Vector2(720, 420)
	appearance_panel.visible = false
	var bg = TextureRect.new()
	bg.texture = load("res://assets/ui/panel.png")
	bg.position = Vector2(0, 0)
	bg.size = Vector2(720, 420)
	appearance_panel.add_child(bg)
	var lbl = Label.new()
	lbl.text = "Ganti Penampilan"
	lbl.position = Vector2(260, 10)
	lbl.add_theme_font_size_override("font_size", 20)
	appearance_panel.add_child(lbl)
	# preview
	var prev = AnimatedSprite2D.new()
	prev.name = "AppearancePreview"
	prev.position = Vector2(120, 160)
	prev.scale = Vector2(1.4, 1.4)
	appearance_panel.add_child(prev)
	# options
	var opts = ["Gender", "Kulit", "Rambut", "Wajah", "Baju"]
	var y = 60
	for o in opts:
		var l = Label.new()
		l.text = o
		l.position = Vector2(260, y)
		l.size = Vector2(120, 30)
		appearance_panel.add_child(l)
		var v = Label.new()
		v.name = "AppValue_" + o
		v.position = Vector2(390, y)
		v.size = Vector2(120, 30)
		appearance_panel.add_child(v)
		var b = Button.new()
		b.text = "Ganti"
		b.position = Vector2(520, y - 4)
		b.size = Vector2(90, 32)
		b.pressed.connect(_cycle_appearance.bind(o))
		appearance_panel.add_child(b)
		y += 44
	var save_btn = Button.new()
	save_btn.text = "Simpan"
	save_btn.position = Vector2(260, 360)
	save_btn.size = Vector2(120, 40)
	save_btn.pressed.connect(_save_appearance)
	appearance_panel.add_child(save_btn)
	var close_btn = Button.new()
	close_btn.text = "Tutup"
	close_btn.position = Vector2(400, 360)
	close_btn.size = Vector2(120, 40)
	close_btn.pressed.connect(func(): _fade_out_panel(appearance_panel))
	appearance_panel.add_child(close_btn)
	add_child(appearance_panel)
	_init_appearance_indices()
	_update_appearance_preview()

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
	v = appearance_panel.get_node("AppValue_Gender") as Label
	if v: v.text = "Laki-laki" if appearance_gender_idx == 0 else "Perempuan"
	v = appearance_panel.get_node("AppValue_Kulit") as Label
	if v: v.text = str(appearance_skin_idx + 1)
	v = appearance_panel.get_node("AppValue_Rambut") as Label
	if v: v.text = str(appearance_hair_idx + 1)
	v = appearance_panel.get_node("AppValue_Wajah") as Label
	if v: v.text = str(appearance_face_idx + 1)
	var sprites = _appearance_sprites()
	v = appearance_panel.get_node("AppValue_Baju") as Label
	if v: v.text = sprites[appearance_clothes_idx % sprites.size()].capitalize()

func _update_appearance_preview() -> void:
	var prev = appearance_panel.get_node("AppearancePreview") as AnimatedSprite2D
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
		# update world character
		var frames = load("res://assets/chars/" + GameState.character_sprite + ".tres")
		if frames and player:
			player.sprite_frames = frames
			player.play("idle-s")
		player.modulate = _skin_color()
		appearance_panel.visible = false
		AudioManager.play_sfx("switch2")

func _skin_color_appearance() -> Color:
	var colors = [Color(1,0.85,0.7), Color(0.9,0.7,0.5), Color(0.7,0.5,0.35), Color(0.45,0.3,0.2)]
	var tints = [Color(0.4,0.25,0.15), Color(0.7,0.5,0.2), Color(0.1,0.1,0.1), Color(0.8,0.3,0.2)]
	return colors[GameState.skin_color] * tints[GameState.hair]

func _toggle_appearance() -> void:
	AudioManager.play_sfx("switch1")
	_init_appearance_indices()
	_update_appearance_values()
	_update_appearance_preview()
	if appearance_panel.visible:
		_fade_out_panel(appearance_panel)
	else:
		_fade_in_panel(appearance_panel)

func _toggle_map_menu() -> void:
	AudioManager.play_sfx("switch1")
	if map_menu.visible:
		_fade_out_panel(map_menu)
	else:
		_fade_in_panel(map_menu)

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
	# size bubble to text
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
	chat_panel = Control.new()
	chat_panel.position = Vector2(60, 60)
	chat_panel.size = Vector2(320, 260)
	chat_panel.visible = false
	var bg = TextureRect.new()
	bg.texture = load("res://assets/ui/panel.png")
	bg.position = Vector2(0, 0)
	bg.size = Vector2(320, 260)
	chat_panel.add_child(bg)
	var lbl = Label.new()
	lbl.text = "Chat"
	lbl.position = Vector2(130, 8)
	chat_panel.add_child(lbl)
	var chat_log = RichTextLabel.new()
	chat_log.name = "ChatLog"
	chat_log.position = Vector2(10, 36)
	chat_log.size = Vector2(300, 180)
	chat_log.bbcode_enabled = true
	chat_panel.add_child(chat_log)
	var input = LineEdit.new()
	input.name = "ChatInput"
	input.position = Vector2(10, 224)
	input.size = Vector2(220, 28)
	chat_panel.add_child(input)
	var send = Button.new()
	send.text = "Kirim"
	send.position = Vector2(236, 224)
	send.size = Vector2(74, 28)
	send.pressed.connect(_send_chat)
	chat_panel.add_child(send)
	add_child(chat_panel)

func _toggle_chat() -> void:
	AudioManager.play_sfx("switch1")
	if chat_panel.visible:
		_fade_out_panel(chat_panel)
	else:
		_fade_in_panel(chat_panel)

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
	inventory_panel = Control.new()
	inventory_panel.position = Vector2(60, 60)
	inventory_panel.size = Vector2(320, 260)
	inventory_panel.visible = false
	var bg = TextureRect.new()
	bg.texture = load("res://assets/ui/panel.png")
	bg.position = Vector2(0, 0)
	bg.size = Vector2(320, 260)
	inventory_panel.add_child(bg)
	var lbl = Label.new()
	lbl.text = "Tas / Inventory"
	lbl.position = Vector2(90, 8)
	inventory_panel.add_child(lbl)
	var info = Label.new()
	info.text = "Ikan: 0\nUang: " + str(GameState.money)
	info.position = Vector2(20, 50)
	inventory_panel.add_child(info)
	add_child(inventory_panel)

func _toggle_inventory() -> void:
	AudioManager.play_sfx("switch1")
	if inventory_panel.visible:
		_fade_out_panel(inventory_panel)
	else:
		_fade_in_panel(inventory_panel)

func _build_shop_panel() -> void:
	shop_panel = Control.new()
	shop_panel.position = Vector2(60, 60)
	shop_panel.size = Vector2(440, 360)
	shop_panel.visible = false
	var bg = TextureRect.new()
	bg.texture = load("res://assets/ui/panel.png")
	bg.position = Vector2(0, 0)
	bg.size = Vector2(440, 360)
	shop_panel.add_child(bg)
	var title = Label.new()
	title.text = "Toko"
	title.position = Vector2(190, 8)
	title.add_theme_font_size_override("font_size", 18)
	shop_panel.add_child(title)
	# money row
	var money_row = Label.new()
	money_row.name = "ShopMoney"
	money_row.text = "Rp " + str(GameState.money)
	money_row.position = Vector2(20, 38)
	money_row.size = Vector2(200, 24)
	shop_panel.add_child(money_row)
	# scroll list
	var scroll = ScrollContainer.new()
	scroll.position = Vector2(16, 68)
	scroll.size = Vector2(408, 220)
	shop_panel.add_child(scroll)
	var vbox = VBoxContainer.new()
	vbox.name = "ShopList"
	vbox.size = Vector2(408, 0)
	scroll.add_child(vbox)
	# sell row
	var sell_fish = Button.new()
	sell_fish.text = "Jual Ikan"
	sell_fish.position = Vector2(20, 300)
	sell_fish.size = Vector2(120, 36)
	sell_fish.pressed.connect(_sell_fish)
	shop_panel.add_child(sell_fish)
	var sell_prod = Button.new()
	sell_prod.text = "Jual Panen"
	sell_prod.position = Vector2(150, 300)
	sell_prod.size = Vector2(120, 36)
	sell_prod.pressed.connect(_sell_produce)
	shop_panel.add_child(sell_prod)
	var close_btn = Button.new()
	close_btn.text = "Tutup"
	close_btn.position = Vector2(300, 300)
	close_btn.size = Vector2(120, 36)
	close_btn.pressed.connect(func(): _fade_out_panel(shop_panel))
	shop_panel.add_child(close_btn)
	add_child(shop_panel)
	_populate_shop()

func _populate_shop() -> void:
	var vbox = shop_panel.get_node("ShopList") as VBoxContainer
	if not vbox:
		return
	for c in vbox.get_children():
		c.queue_free()
	var shop_items = [
		{"kind": "rod", "id": "Joran Bambu", "name": "Joran Bambu", "price": 0, "gender": "all", "icon": "res://assets/ui/button-blue-normal.png"},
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
		row.size = Vector2(400, 48)
		var icon = TextureRect.new()
		icon.texture = load(it.icon)
		icon.expand_mode = TextureRect.EXPAND_IGNORE_SIZE
		icon.stretch_mode = TextureRect.STRETCH_SCALE
		icon.size = Vector2(40, 40)
		row.add_child(icon)
		var name_lbl = Label.new()
		name_lbl.text = it.name
		name_lbl.size = Vector2(160, 40)
		row.add_child(name_lbl)
		var price_lbl = Label.new()
		price_lbl.text = "Rp " + str(it.price)
		price_lbl.size = Vector2(80, 40)
		row.add_child(price_lbl)
		var buy_btn = Button.new()
		buy_btn.text = "Beli"
		buy_btn.size = Vector2(80, 36)
		buy_btn.pressed.connect(_buy_item.bind(it))
		row.add_child(buy_btn)
		vbox.add_child(row)

func _toggle_shop() -> void:
	AudioManager.play_sfx("switch1")
	_populate_shop()
	var m = shop_panel.get_node("ShopMoney") as Label
	if m:
		m.text = "Rp " + str(GameState.money)
	if shop_panel.visible:
		_fade_out_panel(shop_panel)
	else:
		_fade_in_panel(shop_panel)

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
			AudioManager.play_music("click1")
		"ladang":
			AudioManager.play_music("switch2")
		_:
			if current_map_name.begins_with("kolam"):
				AudioManager.play_music("switch1")
			else:
				AudioManager.play_music("rollover1")

func _build_settings_panel() -> void:
	settings_panel = Control.new()
	settings_panel.position = Vector2(240, 120)
	settings_panel.size = Vector2(480, 300)
	settings_panel.visible = false
	settings_panel.modulate = Color(1, 1, 1, 0)
	var bg = TextureRect.new()
	bg.texture = load("res://assets/ui/panel.png")
	bg.position = Vector2(0, 0)
	bg.size = Vector2(480, 300)
	settings_panel.add_child(bg)
	var title = Label.new()
	title.text = "Pengaturan"
	title.position = Vector2(190, 10)
	title.add_theme_font_size_override("font_size", 20)
	settings_panel.add_child(title)
	var ml = Label.new()
	ml.text = "Volume Musik"
	ml.position = Vector2(30, 70)
	settings_panel.add_child(ml)
	var ms = HSlider.new()
	ms.position = Vector2(180, 72)
	ms.size = Vector2(260, 24)
	ms.min_value = 0.0
	ms.max_value = 1.0
	ms.step = 0.01
	ms.value = AudioManager.music_volume
	ms.value_changed.connect(func(v): AudioManager.set_music_volume(v))
	settings_panel.add_child(ms)
	var sl = Label.new()
	sl.text = "Volume Efek"
	sl.position = Vector2(30, 120)
	settings_panel.add_child(sl)
	var ss = HSlider.new()
	ss.position = Vector2(180, 122)
	ss.size = Vector2(260, 24)
	ss.min_value = 0.0
	ss.max_value = 1.0
	ss.step = 0.01
	ss.value = AudioManager.sfx_volume
	ss.value_changed.connect(func(v): AudioManager.set_sfx_volume(v))
	settings_panel.add_child(ss)
	var mute = CheckButton.new()
	mute.text = "Bisukan Semua"
	mute.position = Vector2(30, 170)
	mute.button_pressed = AudioManager.muted
	mute.toggled.connect(func(v): AudioManager.set_muted(v))
	settings_panel.add_child(mute)
	var close = Button.new()
	close.text = "Tutup"
	close.position = Vector2(180, 240)
	close.size = Vector2(120, 36)
	close.pressed.connect(_toggle_settings)
	settings_panel.add_child(close)
	add_child(settings_panel)

func _toggle_settings() -> void:
	AudioManager.play_sfx("switch1")
	if settings_panel.visible:
		var t = create_tween()
		t.tween_property(settings_panel, "modulate:a", 0.0, 0.15)
		t.tween_callback(func(): settings_panel.visible = false)
	else:
		settings_panel.visible = true
		var t = create_tween()
		t.tween_property(settings_panel, "modulate:a", 1.0, 0.15)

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