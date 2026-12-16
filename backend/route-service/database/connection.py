"""Shared DB connection using the existing gen_road config."""
from gen_road.config import DBConfig
from gen_road.db_manager import DatabaseManager

def get_database_manager() -> DatabaseManager:
    return DatabaseManager(DBConfig.from_env())
