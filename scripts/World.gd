extends Control

var player: TextureRect
var player_name_label: Label
var world_container: Control
var money_label: Label
var map_menu: Control
var chat_panel: Control
var inventory_panel: Control
var shop_panel: Control
var fishing_state: int = 0  # 0 idle, 1 casting, 2 waiting, 3 reeling
var fishing_timer: float = 0.0
var fish_label: Label
var joystick_dir: Vector2 = Vector2.ZERO
var speed: float = 120.0
var current_map_name: String = "kota"

func _ready() -> void:
	current_map_name = GameState.current_map
	_build_world()
	_build_ui()
	AudioManager.play_sfx("switch1")

func _build_world() -> void:
	world_container = Control.new()
	world_container.set_anchors_preset(Control.PRESET_FULL_RECT)
	add_child(world_container)

	# Tile background (grass)
	var grass = load("res://assets/tiles/grass.png")
	for y in range(0, 540, 64):
		for x in range(0, 960, 64):
			var t = TextureRect.new()
			t.texture = grass
			t.position = Vector2(x, y)
			t.size = Vector2(64, 64)
			world_container.add_child(t)

	# Water patch (pond) - use water wang tile
	var water = load("res://assets/tiles/wang-water-00.png")
	for y in range(180, 360, 64):
		for x in range(320, 640, 64):
			var t = TextureRect.new()
			t.texture = water
			t.position = Vector2(x, y)
			t.size = Vector2(64, 64)
			world_container.add_child(t)

	# Player
	player = TextureRect.new()
	var ptex = load("res://assets/chars/" + GameState.character_sprite + ".png")
	player.texture = ptex
	player.custom_minimum_size = Vector2(48, 48)
	player.size = Vector2(48, 48)
	player.position = Vector2(456, 246)
	player.expand_mode = TextureRect.EXPAND_IGNORE_SIZE
	player.stretch_mode = TextureRect.STRETCH_KEEP_ASPECT_CENTERED
	player.modulate = _skin_color()
	world_container.add_child(player)

	player_name_label = Label.new()
	player_name_label.text = GameState.player_name
	player_name_label.position = Vector2(player.position.x - 20, player.position.y - 22)
	player_name_label.add_theme_font_size_override("font_size", 12)
	player_name_label.add_theme_color_override("font_color", Color.WHITE)
	player_name_label.add_theme_color_override("font_outline_color", Color.BLACK)
	player_name_label.add_theme_constant_override("outline_size", 2)
	world_container.add_child(player_name_label)

	fish_label = Label.new()
	fish_label.position = Vector2(400, 60)
	fish_label.size = Vector2(160, 30)
	add_child(fish_label)

func _skin_color() -> Color:
	var colors = [Color(1,0.85,0.7), Color(0.9,0.7,0.5), Color(0.7,0.5,0.35), Color(0.45,0.3,0.2)]
	if GameState.skin_color < colors.size():
		return colors[GameState.skin_color]
	return Color.WHITE

func _build_ui() -> void:
	# Money bar
	var money_panel = TextureRect.new()
	money_panel.texture = load("res://assets/ui/panel.png")
	money_panel.position = Vector2(10, 10)
	money_panel.size = Vector2(160, 40)
	add_child(money_panel)
	money_label = Label.new()
	money_label.text = "Rp " + str(GameState.money)
	money_label.position = Vector2(20, 18)
	add_child(money_label)

	# Map menu button
	var map_btn = Button.new()
	map_btn.text = "Peta"
	map_btn.position = Vector2(850, 10)
	map_btn.size = Vector2(90, 40)
	map_btn.pressed.connect(_toggle_map_menu)
	add_child(map_btn)

	# Fishing button
	var fish_btn = Button.new()
	fish_btn.text = "Mancing"
	fish_btn.position = Vector2(850, 60)
	fish_btn.size = Vector2(90, 40)
	fish_btn.pressed.connect(_on_fish_button)
	add_child(fish_btn)

	# Shop button
	var shop_btn = Button.new()
	shop_btn.text = "Toko"
	shop_btn.position = Vector2(850, 110)
	shop_btn.size = Vector2(90, 40)
	shop_btn.pressed.connect(_toggle_shop)
	add_child(shop_btn)

	# Inventory button
	var inv_btn = Button.new()
	inv_btn.text = "Tas"
	inv_btn.position = Vector2(850, 160)
	inv_btn.size = Vector2(90, 40)
	inv_btn.pressed.connect(_toggle_inventory)
	add_child(inv_btn)

	# Chat button
	var chat_btn = Button.new()
	chat_btn.text = "Chat"
	chat_btn.position = Vector2(850, 210)
	chat_btn.size = Vector2(90, 40)
	chat_btn.pressed.connect(_toggle_chat)
	add_child(chat_btn)

	# Mute button
	var mute_btn = Button.new()
	mute_btn.text = "Suara"
	mute_btn.position = Vector2(10, 490)
	mute_btn.size = Vector2(80, 40)
	mute_btn.pressed.connect(func(): AudioManager.set_muted(not AudioManager.muted))
	add_child(mute_btn)

	# Back to login
	var back_btn = Button.new()
	back_btn.text = "Keluar"
	back_btn.position = Vector2(100, 490)
	back_btn.size = Vector2(80, 40)
	back_btn.pressed.connect(func(): get_tree().change_scene_to_file("res://scenes/Login.tscn"))
	add_child(back_btn)

	_build_map_menu()
	_build_chat_panel()
	_build_inventory_panel()
	_build_shop_panel()

func _build_map_menu() -> void:
	map_menu = Control.new()
	map_menu.position = Vector2(200, 80)
	map_menu.size = Vector2(560, 400)
	map_menu.visible = false
	var bg = TextureRect.new()
	bg.texture = load("res://assets/ui/panel.png")
	bg.position = Vector2(0, 0)
	bg.size = Vector2(560, 400)
	map_menu.add_child(bg)
	var lbl = Label.new()
	lbl.text = "Pilih Peta"
	lbl.position = Vector2(230, 10)
	lbl.add_theme_font_size_override("font_size", 20)
	map_menu.add_child(lbl)
	var maps = ["kota", "kolam-1", "kolam-2", "kolam-3", "kolam-4", "kolam-5", "ladang"]
	var y = 50
	for m in maps:
		var b = Button.new()
		b.text = m
		b.position = Vector2(40, y)
		b.size = Vector2(480, 40)
		b.pressed.connect(_travel_to.bind(m))
		map_menu.add_child(b)
		y += 48
	add_child(map_menu)

func _toggle_map_menu() -> void:
	map_menu.visible = not map_menu.visible
	AudioManager.play_sfx("switch1")

func _travel_to(map: String) -> void:
	current_map_name = map
	GameState.current_map = map
	map_menu.visible = false
	AudioManager.play_sfx("switch2")
	# Change background tint per map
	if map.begins_with("kolam"):
		world_container.modulate = Color(0.7, 0.85, 1.0)
	elif map == "ladang":
		world_container.modulate = Color(0.9, 1.0, 0.7)
	else:
		world_container.modulate = Color.WHITE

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
	chat_panel.visible = not chat_panel.visible
	AudioManager.play_sfx("switch1")

func _send_chat() -> void:
	var input = chat_panel.get_node("ChatInput") as LineEdit
	var msg = input.text.strip_edges()
	if msg == "":
		return
	var log = chat_panel.get_node("ChatLog") as RichTextLabel
	log.append_text("[color=white]" + GameState.player_name + ": " + msg + "[/color]\n")
	input.text = ""
	AudioManager.play_sfx("switch2")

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
	inventory_panel.visible = not inventory_panel.visible
	AudioManager.play_sfx("switch1")

func _build_shop_panel() -> void:
	shop_panel = Control.new()
	shop_panel.position = Vector2(60, 60)
	shop_panel.size = Vector2(400, 320)
	shop_panel.visible = false
	var bg = TextureRect.new()
	bg.texture = load("res://assets/ui/panel.png")
	bg.position = Vector2(0, 0)
	bg.size = Vector2(400, 320)
	shop_panel.add_child(bg)
	var lbl = Label.new()
	lbl.text = "Toko"
	lbl.position = Vector2(170, 8)
	shop_panel.add_child(lbl)
	var items = ["Joran Kayu (50)", "Umpan (20)", "Topi (30)"]
	var y = 50
	for it in items:
		var b = Button.new()
		b.text = it
		b.position = Vector2(20, y)
		b.size = Vector2(360, 36)
		b.pressed.connect(_buy_item.bind(it))
		shop_panel.add_child(b)
		y += 44
	add_child(shop_panel)

func _toggle_shop() -> void:
	shop_panel.visible = not shop_panel.visible
	AudioManager.play_sfx("switch1")

func _buy_item(item: String) -> void:
	AudioManager.play_sfx("switch2")
	if item.begins_with("Joran"):
		if GameState.money >= 50:
			GameState.money -= 50
			money_label.text = "Rp " + str(GameState.money)
	if item.begins_with("Umpan"):
		if GameState.money >= 20:
			GameState.money -= 20
			money_label.text = "Rp " + str(GameState.money)
	if item.begins_with("Topi"):
		if GameState.money >= 30:
			GameState.money -= 30
			money_label.text = "Rp " + str(GameState.money)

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
	# Movement
	var dir = Vector2.ZERO
	if Input.is_action_pressed("move_left"): dir.x -= 1
	if Input.is_action_pressed("move_right"): dir.x += 1
	if Input.is_action_pressed("move_up"): dir.y -= 1
	if Input.is_action_pressed("move_down"): dir.y += 1
	if dir != Vector2.ZERO:
		dir = dir.normalized()
		player.position += dir * speed * delta
		player_name_label.position = Vector2(player.position.x - 20, player.position.y - 22)
	# Fishing state machine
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
			# catch fish
			GameState.money += 10
			money_label.text = "Rp " + str(GameState.money)
			fish_label.text = "Dapat ikan! +Rp10"
			fishing_state = 0
			fishing_timer = 0.0
			AudioManager.play_sfx("switch4")