
import { Sun, Moon } from "lucide-react";
import { useTheme } from "../context/ThemeContext";

function GlobalThemeToggle() {
  const { theme, toggleTheme } = useTheme();

  return (
    <button
      type="button"
      className="global-theme-toggle"
      onClick={toggleTheme}
      title={theme === "light" ? "Switch to dark mode" : "Switch to light mode"}
      aria-label="Toggle theme"
    >
      {theme === "light" ? <Moon size={21} /> : <Sun size={21} />}
    </button>
  );
}

export default GlobalThemeToggle;
