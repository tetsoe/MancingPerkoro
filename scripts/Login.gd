extends Control

var username_edit: LineEdit
var password_edit: LineEdit
var status_label: Label
var credits_panel: Control

func _ready() -> void:
	_build_ui()
	AudioManager.play_music("login")

func _build_ui() -> void:
	# Background: use a pleasant landscape tile, scaled to cover.
	var bg = TextureRect.new()
	bg.texture = load("res://assets/tiles/grass-flowers.png")
	bg.expand_mode = TextureRect.EXPAND_IGNORE_SIZE
	bg.stretch_mode = TextureRect.STRETCH_SCALE
	bg.set_anchors_preset(Control.PRESET_FULL_RECT)
	add_child(bg)
	var shade = ColorRect.new()
	shade.color = Color(0.05, 0.12, 0.18, 0.45)
	shade.set_anchors_preset(Control.PRESET_FULL_RECT)
	add_child(shade)

	# Centered panel container (adapts to screen width).
	var center = CenterContainer.new()
	center.set_anchors_preset(Control.PRESET_FULL_RECT)
	add_child(center)

	var panel = TextureRect.new()
	panel.texture = load("res://assets/ui/panel.png")
	panel.expand_mode = TextureRect.EXPAND_IGNORE_SIZE
	panel.stretch_mode = TextureRect.STRETCH_SCALE
	panel.custom_minimum_size = Vector2(460, 420)
	center.add_child(panel)

	var vbox = VBoxContainer.new()
	vbox.position = Vector2(40, 30)
	vbox.size = Vector2(380, 360)
	vbox.add_theme_constant_override("separation", 10)
	panel.add_child(vbox)

	var title = Label.new()
	title.text = "Mancing Perkoro"
	title.horizontal_alignment = HORIZONTAL_ALIGNMENT_CENTER
	title.add_theme_font_size_override("font_size", 30)
	title.add_theme_color_override("font_color", Color(0.98, 0.92, 0.6))
	title.add_theme_color_override("font_outline_color", Color(0.05, 0.08, 0.12))
	title.add_theme_constant_override("outline_size", 3)
	vbox.add_child(title)

	var subtitle = Label.new()
	subtitle.text = "Petualangan memancing online"
	subtitle.horizontal_alignment = HORIZONTAL_ALIGNMENT_CENTER
	subtitle.add_theme_font_size_override("font_size", 13)
	subtitle.add_theme_color_override("font_color", Color(0.85, 0.9, 0.95))
	vbox.add_child(subtitle)

	var spacer = Control.new()
	spacer.custom_minimum_size = Vector2(0, 6)
	vbox.add_child(spacer)

	var ul = Label.new()
	ul.text = "Username"
	ul.add_theme_font_size_override("font_size", 14)
	ul.add_theme_color_override("font_color", Color(0.12, 0.12, 0.16))
	vbox.add_child(ul)
	username_edit = LineEdit.new()
	username_edit.placeholder_text = "Masukkan username"
	username_edit.custom_minimum_size = Vector2(0, 38)
	vbox.add_child(username_edit)

	var pl = Label.new()
	pl.text = "Password"
	pl.add_theme_font_size_override("font_size", 14)
	pl.add_theme_color_override("font_color", Color(0.12, 0.12, 0.16))
	vbox.add_child(pl)
	password_edit = LineEdit.new()
	password_edit.placeholder_text = "Masukkan password"
	password_edit.secret = true
	password_edit.custom_minimum_size = Vector2(0, 38)
	vbox.add_child(password_edit)

	var btn_row = HBoxContainer.new()
	btn_row.add_theme_constant_override("separation", 12)
	vbox.add_child(btn_row)
	var btn_login = _make_button("Masuk")
	btn_login.pressed.connect(_on_login)
	btn_row.add_child(btn_login)
	var btn_reg = _make_button("Daftar")
	btn_reg.pressed.connect(_on_register)
	btn_row.add_child(btn_reg)

	status_label = Label.new()
	status_label.autowrap_mode = TextServer.AUTOWRAP_WORD_SMART
	status_label.custom_minimum_size = Vector2(0, 40)
	status_label.add_theme_font_size_override("font_size", 13)
	status_label.add_theme_color_override("font_color", Color(0.95, 0.3, 0.3))
	vbox.add_child(status_label)

	var cred_btn = _make_button("Kredit")
	cred_btn.custom_minimum_size = Vector2(0, 36)
	cred_btn.pressed.connect(_toggle_credits)
	vbox.add_child(cred_btn)

	_build_credits_panel()

func _make_button(text: String) -> Button:
	var b = Button.new()
	b.text = text
	b.size_flags_horizontal = Control.SIZE_EXPAND_FILL
	b.custom_minimum_size = Vector2(0, 42)
	var tex = load("res://assets/ui/button-blue-normal.png")
	if tex:
		var sb = StyleBoxTexture.new()
		sb.texture = tex
		sb.content_margin_left = 12
		sb.content_margin_right = 12
		sb.content_margin_top = 6
		sb.content_margin_bottom = 6
		b.add_theme_stylebox_override("normal", sb)
		var sbh = StyleBoxTexture.new()
		sbh.texture = tex
		sbh.content_margin_left = 12
		sbh.content_margin_right = 12
		sbh.content_margin_top = 6
		sbh.content_margin_bottom = 6
		b.add_theme_stylebox_override("hover", sbh)
		var sbp = StyleBoxTexture.new()
		sbp.texture = tex
		sbp.content_margin_left = 12
		sbp.content_margin_right = 12
		sbp.content_margin_top = 6
		sbp.content_margin_bottom = 6
		b.add_theme_stylebox_override("pressed", sbp)
	b.add_theme_color_override("font_color", Color(1, 1, 1))
	b.add_theme_font_size_override("font_size", 15)
	return b

func _on_login() -> void:
	var u = username_edit.text.strip_edges()
	var p = password_edit.text
	if u == "" or p == "":
		status_label.text = "Isi username dan password."
		return
	var res = await Network.http_post("/api/login", {"username": u, "password": p})
	if not res.has("data"):
		status_label.text = "Gagal terhubung ke server."
		return
	var data = res.data
	if data.has("error"):
		status_label.text = String(data.error)
		return
	if not (data.has("token") and data.has("player")):
		status_label.text = "Login gagal."
		return
	GameState.player_name = u
	if data.has("token"):
		GameState.token = data.token
	if data.has("player"):
		_apply_player(data.player)
	var has_char = data.has("player") and data.player is Dictionary and data.player.has("character") and data.player.character is Dictionary and not data.player.character.is_empty()
	if has_char:
		get_tree().change_scene_to_file("res://scenes/World.tscn")
	else:
		get_tree().change_scene_to_file("res://scenes/CharacterCreate.tscn")

func _on_register() -> void:
	var u = username_edit.text.strip_edges()
	var p = password_edit.text
	if u == "" or p == "":
		status_label.text = "Isi username dan password."
		return
	var res = await Network.http_post("/api/register", {"username": u, "password": p})
	if not res.has("data"):
		status_label.text = "Gagal terhubung ke server."
		return
	var data = res.data
	if data.has("error"):
		status_label.text = String(data.error)
		return
	if not (data.has("token") and data.has("player")):
		status_label.text = "Daftar gagal."
		return
	GameState.player_name = u
	if data.has("token"):
		GameState.token = data.token
	if data.has("player"):
		_apply_player(data.player)
	get_tree().change_scene_to_file("res://scenes/CharacterCreate.tscn")

func _build_credits_panel() -> void:
	credits_panel = Control.new()
	credits_panel.set_anchors_preset(Control.PRESET_FULL_RECT)
	credits_panel.visible = false
	var dim = ColorRect.new()
	dim.color = Color(0, 0, 0, 0.6)
	dim.set_anchors_preset(Control.PRESET_FULL_RECT)
	credits_panel.add_child(dim)

	var center = CenterContainer.new()
	center.set_anchors_preset(Control.PRESET_FULL_RECT)
	credits_panel.add_child(center)

	var panel = TextureRect.new()
	panel.texture = load("res://assets/ui/panel.png")
	panel.expand_mode = TextureRect.EXPAND_IGNORE_SIZE
	panel.stretch_mode = TextureRect.STRETCH_SCALE
	panel.custom_minimum_size = Vector2(560, 440)
	center.add_child(panel)

	var vbox = VBoxContainer.new()
	vbox.position = Vector2(30, 20)
	vbox.size = Vector2(500, 400)
	vbox.add_theme_constant_override("separation", 8)
	panel.add_child(vbox)

	var title = Label.new()
	title.text = "Mancing Perkoro"
	title.horizontal_alignment = HORIZONTAL_ALIGNMENT_CENTER
	title.add_theme_font_size_override("font_size", 24)
	title.add_theme_color_override("font_color", Color(0.98, 0.92, 0.6))
	title.add_theme_color_override("font_outline_color", Color(0.05, 0.08, 0.12))
	title.add_theme_constant_override("outline_size", 3)
	vbox.add_child(title)

	var dev = Label.new()
	dev.text = "Developer: Ko Tetsoe"
	dev.horizontal_alignment = HORIZONTAL_ALIGNMENT_CENTER
	dev.add_theme_font_size_override("font_size", 14)
	dev.add_theme_color_override("font_color", Color(0.15, 0.15, 0.2))
	vbox.add_child(dev)

	var rt = RichTextLabel.new()
	rt.bbcode_enabled = true
	rt.scroll_active = true
	rt.custom_minimum_size = Vector2(0, 280)
	rt.size_flags_vertical = Control.SIZE_EXPAND_FILL
	rt.add_theme_font_size_override("normal_font_size", 12)
	rt.text = "[b]Aset pihak ketiga[/b]\n\n" + \
		"[b]Musik latar[/b]\n" + \
		"1. Menu Chill Music - pembuat: GarageBand (OpenGameArt) - lisensi CC0 1.0\n" + \
		"2. Feel good slow ambient track with a beat - pembuat: annandistance - lisensi CC0 1.0\n" + \
		"3. Cool City - pembuat: MintoDog - lisensi CC0 1.0\n" + \
		"4. Flowerbed Fields [Loop] - pembuat: Zane Little Music - lisensi CC0 1.0\n\n" + \
		"[b]Efek suara[/b]\n" + \
		"Kenney UI Audio - pembuat: Kenney (kenney.nl) - lisensi CC0 1.0\n\n" + \
		"[b]Aset gambar[/b]\n" + \
		"Aset bawaan proyek (ubin, karakter, antarmuka) - sumber asli tidak tercatat di repositori ini.\n" + \
		"Icon aplikasi (ikan): Swimming Fish - pembuat: You're Perfect Studio (OpenGameArt) - lisensi CC0 1.0.\n"
	vbox.add_child(rt)

	var close = _make_button("Tutup")
	close.custom_minimum_size = Vector2(0, 36)
	close.pressed.connect(_toggle_credits)
	vbox.add_child(close)

	add_child(credits_panel)

func _toggle_credits() -> void:
	if credits_panel.visible:
		credits_panel.visible = false
	else:
		credits_panel.visible = true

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
	if p.has("look") and p.look is Dictionary:
		var lk = p.look
		if lk.has("shirt"): pass
	if p.has("title"): GameState.titles = [String(p.title)]
	if p.has("gm"): GameState.is_gm = bool(p.gm)