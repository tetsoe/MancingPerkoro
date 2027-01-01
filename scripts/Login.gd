extends Control

var username_edit: LineEdit
var password_edit: LineEdit
var status_label: Label
var mode: String = "login"  # login/register

func _ready() -> void:
	_build_ui()

func _build_ui() -> void:
	var bg = ColorRect.new()
	bg.color = Color(0.15, 0.25, 0.4)
	bg.set_anchors_preset(Control.PRESET_FULL_RECT)
	add_child(bg)

	var panel = TextureRect.new()
	panel.texture = load("res://assets/ui/panel.png")
	panel.expand_mode = TextureRect.EXPAND_IGNORE_SIZE
	panel.stretch_mode = TextureRect.STRETCH_SCALE
	panel.custom_minimum_size = Vector2(420, 320)
	panel.position = Vector2(270, 110)
	add_child(panel)

	var title = Label.new()
	title.text = "Mancing Perkoro"
	title.position = Vector2(360, 130)
	title.add_theme_font_size_override("font_size", 28)
	add_child(title)

	var ul = Label.new()
	ul.text = "Username"
	ul.position = Vector2(300, 190)
	add_child(ul)
	username_edit = LineEdit.new()
	username_edit.position = Vector2(300, 215)
	username_edit.size = Vector2(360, 32)
	add_child(username_edit)

	var pl = Label.new()
	pl.text = "Password"
	pl.position = Vector2(300, 260)
	add_child(pl)
	password_edit = LineEdit.new()
	password_edit.position = Vector2(300, 285)
	password_edit.size = Vector2(360, 32)
	password_edit.secret = true
	add_child(password_edit)

	var btn_login = _make_button("Masuk", Vector2(300, 335))
	btn_login.pressed.connect(_on_login)
	add_child(btn_login)

	var btn_reg = _make_button("Daftar", Vector2(490, 335))
	btn_reg.pressed.connect(_on_register)
	add_child(btn_reg)

	status_label = Label.new()
	status_label.position = Vector2(300, 380)
	status_label.size = Vector2(360, 40)
	add_child(status_label)

func _make_button(text: String, pos: Vector2) -> Button:
	var b = Button.new()
	b.text = text
	b.position = pos
	b.size = Vector2(160, 40)
	var tex = load("res://assets/ui/button-blue-normal.png")
	if tex:
		b.icon = tex
	return b

func _on_login() -> void:
	var u = username_edit.text.strip_edges()
	var p = password_edit.text
	if u == "" or p == "":
		status_label.text = "Isi username dan password"
		return
	var res = await Network.http_post("/api/login", {"username": u, "password": p})
	if res.has("data") and res.data.has("ok") and res.data.ok:
		GameState.player_name = u
		if res.data.has("token"):
			GameState.token = res.data.token
		if res.data.has("player") and res.data.player.has("character"):
			_apply_character(res.data.player.character)
			get_tree().change_scene_to_file("res://scenes/World.tscn")
		else:
			get_tree().change_scene_to_file("res://scenes/CharacterCreate.tscn")
	else:
		status_label.text = "Login gagal"

func _on_register() -> void:
	var u = username_edit.text.strip_edges()
	var p = password_edit.text
	if u == "" or p == "":
		status_label.text = "Isi username dan password"
		return
	var res = await Network.http_post("/api/register", {"username": u, "password": p})
	if res.has("data") and res.data.has("ok") and res.data.ok:
		GameState.player_name = u
		if res.data.has("token"):
			GameState.token = res.data.token
		get_tree().change_scene_to_file("res://scenes/CharacterCreate.tscn")
	else:
		status_label.text = "Daftar gagal"

func _apply_character(c: Dictionary) -> void:
	if c.has("gender"): GameState.gender = c.gender
	if c.has("skin"): GameState.skin_color = c.skin
	if c.has("hair"): GameState.hair = c.hair
	if c.has("face"): GameState.face = c.face
	if c.has("clothes"): GameState.clothes = c.clothes
	if c.has("sprite"): GameState.character_sprite = c.sprite