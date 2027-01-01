extends Control

var username_edit: LineEdit
var password_edit: LineEdit
var status_label: Label

func _ready() -> void:
	_build_ui()
	AudioManager.play_music("rollover1")

func _build_ui() -> void:
	# Background from asset, covered (not stretched flat)
	var bg = TextureRect.new()
	bg.texture = load("res://assets/tiles/grass.png")
	bg.expand_mode = TextureRect.EXPAND_IGNORE_SIZE
	bg.stretch_mode = TextureRect.STRETCH_SCALE
	bg.set_anchors_preset(Control.PRESET_FULL_RECT)
	add_child(bg)
	var shade = ColorRect.new()
	shade.color = Color(0, 0, 0, 0.35)
	shade.set_anchors_preset(Control.PRESET_FULL_RECT)
	add_child(shade)

	var panel = TextureRect.new()
	panel.texture = load("res://assets/ui/panel.png")
	panel.expand_mode = TextureRect.EXPAND_IGNORE_SIZE
	panel.stretch_mode = TextureRect.STRETCH_SCALE
	panel.position = Vector2(250, 80)
	panel.size = Vector2(460, 380)
	add_child(panel)

	var title = Label.new()
	title.text = "Mancing Perkoro"
	title.position = Vector2(330, 100)
	title.add_theme_font_size_override("font_size", 32)
	title.add_theme_color_override("font_color", Color(1, 0.95, 0.7))
	title.add_theme_color_override("font_outline_color", Color(0.08, 0.08, 0.1))
	title.add_theme_constant_override("outline_size", 3)
	add_child(title)

	var ul = Label.new()
	ul.text = "Username"
	ul.position = Vector2(300, 175)
	ul.add_theme_font_size_override("font_size", 14)
	add_child(ul)
	username_edit = LineEdit.new()
	username_edit.position = Vector2(300, 200)
	username_edit.size = Vector2(360, 36)
	add_child(username_edit)

	var pl = Label.new()
	pl.text = "Password"
	pl.position = Vector2(300, 250)
	pl.add_theme_font_size_override("font_size", 14)
	add_child(pl)
	password_edit = LineEdit.new()
	password_edit.position = Vector2(300, 275)
	password_edit.size = Vector2(360, 36)
	password_edit.secret = true
	add_child(password_edit)

	var btn_login = _make_button("Masuk", Vector2(300, 330))
	btn_login.pressed.connect(_on_login)
	add_child(btn_login)

	var btn_reg = _make_button("Daftar", Vector2(490, 330))
	btn_reg.pressed.connect(_on_register)
	add_child(btn_reg)

	status_label = Label.new()
	status_label.position = Vector2(300, 390)
	status_label.size = Vector2(360, 50)
	status_label.autowrap_mode = TextServer.AUTOWRAP_WORD_SMART
	status_label.add_theme_font_size_override("font_size", 13)
	add_child(status_label)

func _make_button(text: String, pos: Vector2) -> Button:
	var b = Button.new()
	b.text = text
	b.position = pos
	b.size = Vector2(170, 46)
	var tex = load("res://assets/ui/button-blue-normal.png")
	if tex:
		b.icon = tex
		b.expand_icon = true
	return b

func _on_login() -> void:
	var u = username_edit.text.strip_edges()
	var p = password_edit.text
	if u == "" or p == "":
		status_label.text = "Isi username dan password."
		return
	var res = await Network.http_post("/api/login", {"username": u, "password": p})
	if res.has("data") and res.data.has("ok") and res.data.ok:
		GameState.player_name = u
		if res.data.has("token"):
			GameState.token = res.data.token
		if res.data.has("player"):
			_apply_player(res.data.player)
		if res.data.has("player") and res.data.player.has("character"):
			get_tree().change_scene_to_file("res://scenes/World.tscn")
		else:
			get_tree().change_scene_to_file("res://scenes/CharacterCreate.tscn")
	else:
		status_label.text = "Login gagal. Periksa username dan password."

func _on_register() -> void:
	var u = username_edit.text.strip_edges()
	var p = password_edit.text
	if u == "" or p == "":
		status_label.text = "Isi username dan password."
		return
	var res = await Network.http_post("/api/register", {"username": u, "password": p})
	if res.has("data") and res.data.has("ok") and res.data.ok:
		GameState.player_name = u
		if res.data.has("token"):
			GameState.token = res.data.token
		if res.data.has("player"):
			_apply_player(res.data.player)
		get_tree().change_scene_to_file("res://scenes/CharacterCreate.tscn")
	else:
		status_label.text = "Daftar gagal. Username mungkin sudah dipakai."

func _apply_player(p: Dictionary) -> void:
	if p.has("level"): GameState.level = int(p.level)
	if p.has("money"): GameState.money = int(p.money)
	if p.has("map"): GameState.current_map = String(p.map)
	if p.has("gender"): GameState.gender = String(p.gender)
	if p.has("character") and p.character is Dictionary:
		var c = p.character
		if c.has("gender"): GameState.gender = String(c.gender)
		if c.has("skin"): GameState.skin_color = int(c.skin)
		if c.has("hair"): GameState.hair = int(c.hair)
		if c.has("face"): GameState.face = int(c.face)
		if c.has("clothes"): GameState.clothes = int(c.clothes)
		if c.has("sprite"): GameState.character_sprite = String(c.sprite)
	if p.has("title"): GameState.titles = [String(p.title)]
	if p.has("gm"): GameState.is_gm = bool(p.gm)