import Swal, { type SweetAlertIcon } from 'sweetalert2';
import 'sweetalert2/dist/sweetalert2.min.css';
import './formNotifications.css';

export async function notifyForm(icon: SweetAlertIcon, title: string, text?: string) {
  try {
    await Swal.fire({
      icon,
      titleText: title,
      text,
      theme: document.documentElement.classList.contains('dark') ? 'dark' : 'light',
      confirmButtonText: 'OK',
      focusConfirm: true,
      keydownListenerCapture: true,
      stopKeydownPropagation: true,
      allowOutsideClick: false,
      heightAuto: false,
      customClass: { container: 'acadlytic-form-notification' },
    });
  } catch (error) {
    // A presentation failure cannot change the outcome of an API operation.
    console.error('Unable to display form notification.', error);
  }
}
