extends Node

var player_name: String = ""
var token: String = ""
var gender: String = "male"  # male/female
var skin_color: int = 0
var hair: int = 0
var face: int = 0
var clothes: int = 0
var character_sprite: String = "chef"
var money: int = 0
var level: int = 1
var inventory: Array = []
var current_map: String = "kota"
var is_gm: bool = false
var friends: Array = []
var titles: Array = []

func reset() -> void:
	player_name = ""
	gender = "male"
	skin_color = 0
	hair = 0
	face = 0
	clothes = 0
	character_sprite = "chef"
	money = 0
	level = 1
	inventory = []
	current_map = "kota"
	is_gm = false
	friends = []
	titles = []